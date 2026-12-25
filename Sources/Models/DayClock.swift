import SwiftUI

/// Today's date, kept right when the app stays open past midnight or comes back the next day.
@MainActor
@Observable
final class DayClock {
    static let shared = DayClock()

    private(set) var today = Calendar.current.startOfDay(for: .now)

    private init() {
        // Sent at midnight, and when the clock or time zone changes; also delivered on return to the app
        NotificationCenter.default.addObserver(
            forName: UIApplication.significantTimeChangeNotification,
            object: nil,
            queue: .main
        ) { _ in
            MainActor.assumeIsolated { DayClock.shared.refresh() }
        }
    }

    func refresh() {
        let current = Calendar.current.startOfDay(for: .now)
        if current != today { today = current }
    }
}
