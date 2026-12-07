import CryptoKit
import Foundation
import Security

enum SafeLockHelper {
    private static let service = "com.legacy.HabitTracker.safelock"
    private static let account = "pin_digest_v1"
    private static let enabledKey = "safeLockEnabled"
    private static let legacyPinKey = "safeLockPin"

    static var isLockActive: Bool {
        migrateLegacyIfNeeded()
        return UserDefaults.standard.bool(forKey: enabledKey) && loadRecord() != nil
    }

    static func migrateLegacyIfNeeded() {
        let defaults = UserDefaults.standard
        if let legacy = defaults.string(forKey: legacyPinKey), legacy.count == 4 {
            if loadRecord() == nil {
                savePin(legacy, enableLock: defaults.bool(forKey: enabledKey))
            }
            defaults.removeObject(forKey: legacyPinKey)
        }
    }

    static func savePin(_ pin: String, enableLock: Bool = true) {
        guard pin.count == 4 else { return }
        var saltBytes = [UInt8](repeating: 0, count: 16)
        _ = SecRandomCopyBytes(kSecRandomDefault, saltBytes.count, &saltBytes)
        let saltData = Data(saltBytes)
        let digest = sha256(pin: pin, salt: saltData)
        let encoded = "\(saltData.base64EncodedString()):\(digest.base64EncodedString())"
        saveRecord(encoded)
        UserDefaults.standard.set(enableLock, forKey: enabledKey)
        UserDefaults.standard.removeObject(forKey: legacyPinKey)
    }

    static func verify(attempt: String) -> Bool {
        migrateLegacyIfNeeded()
        guard attempt.count == 4, let stored = loadRecord() else { return false }
        let parts = stored.split(separator: ":", maxSplits: 1)
        guard parts.count == 2,
              let saltData = Data(base64Encoded: String(parts[0])),
              let expectedData = Data(base64Encoded: String(parts[1])) else {
            return false
        }
        let actualData = sha256(pin: attempt, salt: saltData)
        guard actualData.count == expectedData.count else { return false }
        var diff: UInt8 = 0
        for (a, b) in zip(actualData, expectedData) {
            diff |= (a ^ b)
        }
        return diff == 0
    }

    static func clearPin() {
        UserDefaults.standard.set(false, forKey: enabledKey)
        UserDefaults.standard.removeObject(forKey: legacyPinKey)
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]
        SecItemDelete(query as CFDictionary)
    }

    private static func sha256(pin: String, salt: Data) -> Data {
        var input = Data()
        input.append(salt)
        input.append(Data(pin.utf8))
        return Data(SHA256.hash(data: input))
    }

    private static func saveRecord(_ value: String) {
        let valueData = Data(value.utf8)
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]
        SecItemDelete(query as CFDictionary)
        var addQuery = query
        addQuery[kSecValueData as String] = valueData
        addQuery[kSecAttrAccessible as String] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
        SecItemAdd(addQuery as CFDictionary, nil)
    }

    private static func loadRecord() -> String? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        var result: AnyObject?
        let status = SecItemCopyMatching(query as CFDictionary, &result)
        guard status == errSecSuccess, let data = result as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }
}
