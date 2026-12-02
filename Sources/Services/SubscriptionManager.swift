import Foundation
import Observation
import StoreKit

/// Manages StoreKit 2 Pro subscriptions and syncs entitlement state with Supabase.
@MainActor
@Observable
final class SubscriptionManager {

    var isSubscribed: Bool = false
    var products: [Product] = []
    var statusMessage: String?
    var isLoading: Bool = false

    private static let subscribedKey = "is_pro_subscribed"
    private var updatesTask: Task<Void, Never>?

    init() {
        self.isSubscribed = UserDefaults.standard.bool(forKey: Self.subscribedKey)
        startTransactionListener()
    }

    func refresh(syncService: SupabaseSyncService? = nil) async {
        await loadProducts()
        await updateEntitlements(syncService: syncService)
    }

    func loadProducts() async {
        let ids = [AppConfig.proMonthlyProductID, AppConfig.proYearlyProductID]
        if let loaded = try? await Product.products(for: ids) {
            self.products = loaded.sorted { $0.price < $1.price }
        }
    }

    func updateEntitlements(syncService: SupabaseSyncService? = nil) async {
        var hasStoreEntitlement = false
        for await result in Transaction.currentEntitlements {
            if case .verified(let transaction) = result,
               transaction.revocationDate == nil,
               (transaction.productID == AppConfig.proMonthlyProductID ||
                transaction.productID == AppConfig.proYearlyProductID) {
                hasStoreEntitlement = true
            }
        }

        var hasRemoteEntitlement = false
        if let syncService {
            if syncService.isAuthenticated {
                let vipAllowlisted = AppConfig.isComplimentaryProEmail(syncService.currentUserEmail)
                let remotePro = await syncService.fetchProStatus()
                hasRemoteEntitlement = remotePro || vipAllowlisted || syncService.isAdmin
            }
        }

        let active = hasStoreEntitlement || hasRemoteEntitlement
        setSubscribed(active, syncService: hasStoreEntitlement ? syncService : nil)
    }

    func purchase(productID: String, syncService: SupabaseSyncService? = nil) async {
        statusMessage = nil
        isLoading = true
        defer { isLoading = false }

        if products.isEmpty {
            await loadProducts()
        }

        guard let product = products.first(where: { $0.id == productID }) else {
            statusMessage = "Subscription products require App Store Connect setup (\(productID))."
            return
        }

        do {
            let result = try await product.purchase()
            switch result {
            case .success(let verification):
                if case .verified(let transaction) = verification {
                    await transaction.finish()
                    setSubscribed(true, syncService: syncService)
                    statusMessage = "Pro subscription active! All ads removed."
                } else {
                    statusMessage = "Purchase verification failed."
                }
            case .pending:
                statusMessage = "Purchase is pending approval."
            case .userCancelled:
                break
            @unknown default:
                break
            }
        } catch {
            statusMessage = error.localizedDescription
        }
    }

    func restorePurchases(syncService: SupabaseSyncService? = nil) async {
        statusMessage = "Checking purchases..."
        isLoading = true
        defer { isLoading = false }

        try? await AppStore.sync()
        await updateEntitlements(syncService: syncService)
        if isSubscribed {
            statusMessage = "Pro subscription restored!"
        } else {
            statusMessage = "No active Pro subscription found."
        }
    }

    private func setSubscribed(_ subscribed: Bool, syncService: SupabaseSyncService?) {
        self.isSubscribed = subscribed
        UserDefaults.standard.set(subscribed, forKey: Self.subscribedKey)
        if subscribed, let syncService, syncService.isConfigured, syncService.isAuthenticated {
            Task {
                await syncService.syncProStatus(isPro: true)
            }
        }
    }

    private func startTransactionListener() {
        updatesTask = Task { [weak self] in
            for await result in Transaction.updates {
                guard let self else { break }
                if case .verified(let transaction) = result {
                    await transaction.finish()
                    if transaction.revocationDate == nil {
                        self.setSubscribed(true, syncService: nil)
                    }
                }
            }
        }
    }
}
