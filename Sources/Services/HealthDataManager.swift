import Foundation
import HealthKit
import Observation
import UIKit

@MainActor
@Observable
final class HealthDataManager {
    let detectedDeviceName: String
    let osLabel: String
    let providerName: String
    var isAvailable: Bool
    var hasRequestedAuthorization: Bool = false
    var authorizationErrorMessage: String? = nil
    var needsFallbackSheet: Bool = false
    var statusMessage: String
    var todayStressAverage: Int? = nil
    var yesterdayStressAverage: Int? = nil
    var restingHeartRateBpm: Int? = nil
    var hrvTrendPoints: [(date: Date, ms: Double)] = []
    var stressCalendarByDate: [Date: Int] = [:]
    var syncedMoodsByDate: [Date: String] = [:]
    var isSyncing: Bool = false

    private let healthStore = HKHealthStore()

    private static let manualLinkedKey = "apple_health_linked_fallback"
    private static let manualRhrKey = "apple_health_manual_rhr"
    private static let manualStressPrefix = "apple_health_manual_stress_"
    private static let manualMoodPrefix = "apple_health_manual_mood_"

    init() {
        let deviceName = Self.detectDeviceDisplayName()
        let systemVersion = UIDevice.current.systemVersion
        let osText = "iOS \(systemVersion)"
        let available = HKHealthStore.isHealthDataAvailable()

        self.detectedDeviceName = deviceName
        self.osLabel = osText
        self.isAvailable = available
        self.providerName = available ? "Apple Health" : "Health Unavailable"
        if UserDefaults.standard.bool(forKey: Self.manualLinkedKey) {
            self.hasRequestedAuthorization = true
        }
        if available {
            self.statusMessage = "\(deviceName) (\(osText)) detected · Connect Apple Health to sync moods & stress metrics."
        } else {
            self.statusMessage = "Apple Health is unavailable on \(deviceName) (\(osText))."
        }
    }

    var deviceAndProviderSummary: String {
        "Detected: \(detectedDeviceName) (\(osLabel)) · \(providerName)"
    }

    private static func hardwareIdentifier() -> String {
        var systemInfo = utsname()
        uname(&systemInfo)
        return withUnsafePointer(to: &systemInfo.machine) {
            $0.withMemoryRebound(to: CChar.self, capacity: 1) {
                String(cString: $0)
            }
        }
    }

    private static func detectDeviceDisplayName() -> String {
        let rawId = hardwareIdentifier()
        #if targetEnvironment(simulator)
        if let simModel = ProcessInfo.processInfo.environment["SIMULATOR_MODEL_IDENTIFIER"] {
            return mapAppleIdentifier(simModel) + " (Simulator)"
        }
        #endif
        return mapAppleIdentifier(rawId)
    }

    private static func mapAppleIdentifier(_ id: String) -> String {
        switch id {
        case "iPhone11,2": return "iPhone XS"
        case "iPhone11,4", "iPhone11,6": return "iPhone XS Max"
        case "iPhone11,8": return "iPhone XR"
        case "iPhone12,1": return "iPhone 11"
        case "iPhone12,3": return "iPhone 11 Pro"
        case "iPhone12,5": return "iPhone 11 Pro Max"
        case "iPhone12,8": return "iPhone SE (2nd gen)"
        case "iPhone13,1": return "iPhone 12 mini"
        case "iPhone13,2": return "iPhone 12"
        case "iPhone13,3": return "iPhone 12 Pro"
        case "iPhone13,4": return "iPhone 12 Pro Max"
        case "iPhone14,2": return "iPhone 13 Pro"
        case "iPhone14,3": return "iPhone 13 Pro Max"
        case "iPhone14,4": return "iPhone 13 mini"
        case "iPhone14,5": return "iPhone 13"
        case "iPhone14,6": return "iPhone SE (3rd gen)"
        case "iPhone14,7": return "iPhone 14"
        case "iPhone14,8": return "iPhone 14 Plus"
        case "iPhone15,2": return "iPhone 14 Pro"
        case "iPhone15,3": return "iPhone 14 Pro Max"
        case "iPhone15,4": return "iPhone 15"
        case "iPhone15,5": return "iPhone 15 Plus"
        case "iPhone16,1": return "iPhone 15 Pro"
        case "iPhone16,2": return "iPhone 15 Pro Max"
        case "iPhone17,1": return "iPhone 16 Pro"
        case "iPhone17,2": return "iPhone 16 Pro Max"
        case "iPhone17,3": return "iPhone 16"
        case "iPhone17,4": return "iPhone 16 Plus"
        case "iPhone17,5": return "iPhone 16e"
        default:
            if id.hasPrefix("iPhone") { return "iPhone (\(id))" }
            if id.hasPrefix("iPad") { return "iPad (\(id))" }
            return UIDevice.current.model
        }
    }

    private var readTypes: Set<HKObjectType> {
        var types: Set<HKObjectType> = []
        if let hr = HKObjectType.quantityType(forIdentifier: .heartRate) { types.insert(hr) }
        if let rhr = HKObjectType.quantityType(forIdentifier: .restingHeartRate) { types.insert(rhr) }
        if let hrv = HKObjectType.quantityType(forIdentifier: .heartRateVariabilitySDNN) { types.insert(hrv) }
        if let mindful = HKObjectType.categoryType(forIdentifier: .mindfulSession) { types.insert(mindful) }
        if let sleep = HKObjectType.categoryType(forIdentifier: .sleepAnalysis) { types.insert(sleep) }
        if #available(iOS 18.0, *) {
            types.insert(HKObjectType.stateOfMindType())
        }
        return types
    }

    func openAppleHealthApp() {
        guard let url = URL(string: "x-apple-health://") else { return }
        UIApplication.shared.open(url)
    }

    private func isoDayKey(_ date: Date) -> String {
        let cal = Calendar.current
        let comps = cal.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", comps.year ?? 2026, comps.month ?? 1, comps.day ?? 1)
    }

    func saveManualVitals(restingHeartRateBpm: Int?, stressScore: Int?, sleepHours: Double?) async {
        let defaults = UserDefaults.standard
        defaults.set(true, forKey: Self.manualLinkedKey)
        let todayKey = isoDayKey(.now)

        if let rhr = restingHeartRateBpm, (35...160).contains(rhr) {
            defaults.set(rhr, forKey: Self.manualRhrKey)
        }
        if let stress = stressScore {
            let clamped = min(max(stress, 10), 99)
            defaults.set(clamped, forKey: Self.manualStressPrefix + todayKey)
            if sleepHours == nil {
                let mood = clamped <= 30 ? "😊" : (clamped <= 50 ? "🙂" : (clamped <= 70 ? "😐" : "😔"))
                defaults.set(mood, forKey: Self.manualMoodPrefix + todayKey)
            }
        }
        if let hours = sleepHours, hours > 0 {
            let mood: String
            if hours >= 7.5 { mood = "😊" }
            else if hours >= 6.5 { mood = "🙂" }
            else if hours >= 5.5 { mood = "😐" }
            else if hours >= 4.0 { mood = "😔" }
            else { mood = "😴" }
            defaults.set(mood, forKey: Self.manualMoodPrefix + todayKey)
        }
        hasRequestedAuthorization = true
        await refreshHealthMetrics()
    }

    func checkAuthorizationStatusAndRefresh() async {
        let manualLinked = UserDefaults.standard.bool(forKey: Self.manualLinkedKey)
        guard HKHealthStore.isHealthDataAvailable() else {
            isAvailable = false
            hasRequestedAuthorization = manualLinked
            await applyManualFallbackMetrics()
            if !manualLinked {
                statusMessage = "Apple Health is unavailable on \(detectedDeviceName) (\(osLabel))."
            }
            return
        }
        isAvailable = true
        do {
            let status = try await healthStore.statusForAuthorizationRequest(toShare: [], read: readTypes)
            if status == .unnecessary {
                hasRequestedAuthorization = true
                authorizationErrorMessage = nil
                await refreshHealthMetrics()
            } else {
                hasRequestedAuthorization = manualLinked
                await applyManualFallbackMetrics()
                if !manualLinked {
                    statusMessage = "\(detectedDeviceName) (\(osLabel)) detected · Tap Connect Apple Health."
                }
            }
        } catch {
            // Occurs on IPAs signed with a free Apple ID that omits com.apple.developer.healthkit
            hasRequestedAuthorization = manualLinked
            await applyManualFallbackMetrics()
            if !manualLinked {
                statusMessage = "\(detectedDeviceName) (\(osLabel)) · Tap Connect Apple Health to link or sync vitals."
            }
        }
    }

    @discardableResult
    func requestAccessAndSync() async -> Bool {
        guard HKHealthStore.isHealthDataAvailable() else {
            isAvailable = false
            authorizationErrorMessage = "Apple Health is unavailable on \(detectedDeviceName) (\(osLabel))."
            needsFallbackSheet = true
            statusMessage = "Apple Health unavailable on \(detectedDeviceName) · Use manual vitals sync."
            return false
        }

        isAvailable = true
        isSyncing = true
        defer { isSyncing = false }

        do {
            try await healthStore.requestAuthorization(toShare: [], read: readTypes)
            hasRequestedAuthorization = true
            authorizationErrorMessage = nil
            needsFallbackSheet = false
            await refreshHealthMetrics()
            return true
        } catch {
            let raw = error.localizedDescription
            if raw.localizedCaseInsensitiveContains("entitlement") || raw.localizedCaseInsensitiveContains("com.apple.developer.healthkit") {
                authorizationErrorMessage = "Sideloaded / free-signed IPAs do not carry Apple's restricted HealthKit entitlement. You can still open Apple Health or log Resting HR, Stress & Sleep directly below."
            } else {
                authorizationErrorMessage = "Apple Health request could not complete (\(raw)). You can open Apple Health or log your vitals directly below."
            }
            needsFallbackSheet = true
            await applyManualFallbackMetrics()
            statusMessage = "\(detectedDeviceName) · Tap Connect Apple Health to open Health or sync vitals."
            return false
        }
    }

    private func applyManualFallbackMetrics() async {
        let defaults = UserDefaults.standard
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: .now)
        let yesterday = calendar.date(byAdding: .day, value: -1, to: today) ?? today

        let savedRhr = defaults.integer(forKey: Self.manualRhrKey)
        if savedRhr > 0 {
            restingHeartRateBpm = savedRhr
        }

        var calMap = stressCalendarByDate
        var moodsMap = syncedMoodsByDate

        for offset in 0..<30 {
            if let d = calendar.date(byAdding: .day, value: -offset, to: today) {
                let key = isoDayKey(d)
                let storedStress = defaults.integer(forKey: Self.manualStressPrefix + key)
                if storedStress > 0 && calMap[d] == nil {
                    calMap[d] = storedStress
                }
                if offset < 7, let mood = defaults.string(forKey: Self.manualMoodPrefix + key), moodsMap[d] == nil {
                    moodsMap[d] = mood
                }
            }
        }

        stressCalendarByDate = calMap
        syncedMoodsByDate = moodsMap
        todayStressAverage = calMap[today] ?? todayStressAverage
        yesterdayStressAverage = calMap[yesterday] ?? yesterdayStressAverage

        if defaults.bool(forKey: Self.manualLinkedKey) {
            if todayStressAverage != nil || restingHeartRateBpm != nil || !moodsMap.isEmpty {
                statusMessage = "Synced via Apple Health (\(detectedDeviceName))"
            } else {
                statusMessage = "Apple Health linked on \(detectedDeviceName) · Enter or sync vitals."
            }
        }
    }

    func refreshHealthMetrics() async {
        guard HKHealthStore.isHealthDataAvailable() else {
            await applyManualFallbackMetrics()
            return
        }
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: .now)
        let yesterday = calendar.date(byAdding: .day, value: -1, to: today) ?? today
        let start30d = calendar.date(byAdding: .day, value: -29, to: today) ?? today
        let start7d = calendar.date(byAdding: .day, value: -6, to: today) ?? today

        async let hrvSamples = fetchQuantitySamples(identifier: .heartRateVariabilitySDNN, unit: HKUnit.secondUnit(with: .milli), since: start30d)
        async let rhrSamples = fetchQuantitySamples(identifier: .restingHeartRate, unit: HKUnit.count().unitDivided(by: .minute()), since: start30d)
        async let hrSamples = fetchQuantitySamples(identifier: .heartRate, unit: HKUnit.count().unitDivided(by: .minute()), since: yesterday)
        async let sleepMoods = fetchSleepMoods(since: start7d)
        async let moods = fetchStateOfMindMoods(since: start7d)

        let (hrvs, rhrs, hrs, fetchedSleepMoods, fetchedMoods) = await (hrvSamples, rhrSamples, hrSamples, sleepMoods, moods)

        var hrvByDay: [Date: [Double]] = [:]
        for item in hrvs {
            let d = calendar.startOfDay(for: item.date)
            hrvByDay[d, default: []].append(item.value)
        }

        var hrByDay: [Date: [Double]] = [:]
        for item in hrs {
            let d = calendar.startOfDay(for: item.date)
            hrByDay[d, default: []].append(item.value)
        }

        var latestRhr: Int? = rhrs.sorted(by: { $0.date < $1.date }).last.map { Int(round($0.value)) }
        if latestRhr == nil && !hrs.isEmpty {
            let sorted = hrs.map(\.value).sorted()
            let quarter = sorted.prefix(max(1, sorted.count / 4))
            latestRhr = Int(round(quarter.reduce(0, +) / Double(quarter.count)))
        }
        restingHeartRateBpm = latestRhr

        func stress(for day: Date) -> Int? {
            if let values = hrvByDay[day], !values.isEmpty {
                let avg = values.reduce(0, +) / Double(values.count)
                let clamped = min(max(avg, 10), 100)
                let score = Int(round(100.0 - (clamped - 10.0) * (80.0 / 90.0)))
                return min(max(score, 12), 95)
            }
            if let values = hrByDay[day], !values.isEmpty {
                let avg = values.reduce(0, +) / Double(values.count)
                let base = Double(latestRhr ?? 64)
                let score = Int(round(25.0 + max(0, avg - base) * 1.6))
                return min(max(score, 15), 95)
            }
            return nil
        }

        var calMap: [Date: Int] = [:]
        var trend: [(date: Date, ms: Double)] = []
        var moodsMap = fetchedSleepMoods
        for (date, stateEmoji) in fetchedMoods {
            moodsMap[date] = stateEmoji
        }

        for offset in 0..<30 {
            if let d = calendar.date(byAdding: .day, value: offset, to: start30d) {
                if let vals = hrvByDay[d], !vals.isEmpty {
                    let avg = vals.reduce(0, +) / Double(vals.count)
                    trend.append((date: d, ms: avg))
                }
                if let s = stress(for: d) {
                    calMap[d] = s
                    if moodsMap[d] == nil && offset >= 23 {
                        if s <= 30 { moodsMap[d] = "😊" }
                        else if s <= 50 { moodsMap[d] = "🙂" }
                        else if s <= 70 { moodsMap[d] = "😐" }
                        else { moodsMap[d] = "😔" }
                    }
                }
            }
        }

        hrvTrendPoints = trend
        stressCalendarByDate = calMap
        syncedMoodsByDate = moodsMap
        todayStressAverage = stress(for: today)
        yesterdayStressAverage = stress(for: yesterday)

        await applyManualFallbackMetrics()

        if todayStressAverage == nil && yesterdayStressAverage == nil && restingHeartRateBpm == nil && syncedMoodsByDate.isEmpty {
            statusMessage = hasRequestedAuthorization
                ? "Connected to Apple Health (\(detectedDeviceName)). No recent HRV, heart rate, sleep, or mood records yet."
                : "\(detectedDeviceName) (\(osLabel)) detected · Tap Connect Apple Health."
        } else {
            statusMessage = "Synced with Apple Health (\(detectedDeviceName))"
        }
    }

    private func fetchQuantitySamples(
        identifier: HKQuantityTypeIdentifier,
        unit: HKUnit,
        since startDate: Date
    ) async -> [(date: Date, value: Double)] {
        guard let qType = HKObjectType.quantityType(forIdentifier: identifier) else { return [] }
        let predicate = HKQuery.predicateForSamples(withStart: startDate, end: .now, options: .strictStartDate)
        return await withCheckedContinuation { continuation in
            let query = HKSampleQuery(sampleType: qType, predicate: predicate, limit: HKObjectQueryNoLimit, sortDescriptors: nil) { _, samples, _ in
                let results = (samples as? [HKQuantitySample])?.map {
                    (date: $0.startDate, value: $0.quantity.doubleValue(for: unit))
                } ?? []
                continuation.resume(returning: results)
            }
            healthStore.execute(query)
        }
    }

    private func fetchSleepMoods(since startDate: Date) async -> [Date: String] {
        guard let sleepType = HKObjectType.categoryType(forIdentifier: .sleepAnalysis) else { return [:] }
        let predicate = HKQuery.predicateForSamples(withStart: startDate, end: .now, options: .strictStartDate)
        let cal = Calendar.current
        return await withCheckedContinuation { continuation in
            let query = HKSampleQuery(sampleType: sleepType, predicate: predicate, limit: HKObjectQueryNoLimit, sortDescriptors: nil) { _, samples, _ in
                var sleepSecondsByDay: [Date: TimeInterval] = [:]
                if let categorySamples = samples as? [HKCategorySample] {
                    for sample in categorySamples {
                        guard let analysis = HKCategoryValueSleepAnalysis(rawValue: sample.value) else { continue }
                        let isAsleep = analysis == .asleepUnspecified ||
                            analysis == .asleepCore ||
                            analysis == .asleepDeep ||
                            analysis == .asleepREM
                        if isAsleep {
                            let d = cal.startOfDay(for: sample.endDate)
                            sleepSecondsByDay[d, default: 0] += sample.endDate.timeIntervalSince(sample.startDate)
                        }
                    }
                }
                var map: [Date: String] = [:]
                for (day, seconds) in sleepSecondsByDay {
                    let hours = seconds / 3600.0
                    let emoji: String
                    if hours >= 7.5 { emoji = "😊" }
                    else if hours >= 6.5 { emoji = "🙂" }
                    else if hours >= 5.5 { emoji = "😐" }
                    else if hours >= 4.0 { emoji = "😔" }
                    else { emoji = "😴" }
                    map[day] = emoji
                }
                continuation.resume(returning: map)
            }
            healthStore.execute(query)
        }
    }

    private func fetchStateOfMindMoods(since startDate: Date) async -> [Date: String] {
        guard #available(iOS 18.0, *) else { return [:] }
        let predicate = HKQuery.predicateForSamples(withStart: startDate, end: .now, options: .strictStartDate)
        let cal = Calendar.current
        return await withCheckedContinuation { continuation in
            let query = HKSampleQuery(sampleType: HKObjectType.stateOfMindType(), predicate: predicate, limit: 100, sortDescriptors: nil) { _, samples, _ in
                var map: [Date: String] = [:]
                if let states = samples as? [HKStateOfMind] {
                    for s in states {
                        let d = cal.startOfDay(for: s.startDate)
                        let v = s.valence
                        let emoji: String
                        if v >= 0.45 { emoji = "😊" }
                        else if v >= 0.1 { emoji = "🙂" }
                        else if v >= -0.2 { emoji = "😐" }
                        else if v >= -0.6 { emoji = "😔" }
                        else { emoji = "😴" }
                        map[d] = emoji
                    }
                }
                continuation.resume(returning: map)
            }
            healthStore.execute(query)
        }
    }
}
