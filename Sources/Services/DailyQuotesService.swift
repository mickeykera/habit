import Foundation

struct DailyQuote: Sendable {
    let text: String
    let author: String
    let isLiveFromInternet: Bool
}

enum DailyQuotesService {
    private static let fallbackQuotes: [DailyQuote] = [
        DailyQuote(text: "We are what we repeatedly do. Excellence, then, is not an act, but a habit.", author: "Will Durant", isLiveFromInternet: false),
        DailyQuote(text: "Small daily improvements over time lead to stunning results.", author: "Robin Sharma", isLiveFromInternet: false),
        DailyQuote(text: "You do not rise to the level of your goals. You fall to the level of your systems.", author: "James Clear", isLiveFromInternet: false),
        DailyQuote(text: "Motivation is what gets you started. Habit is what keeps you going.", author: "Jim Ryun", isLiveFromInternet: false),
        DailyQuote(text: "Success is the sum of small efforts, repeated day in and day out.", author: "Robert Collier", isLiveFromInternet: false)
    ]

    private struct ZenQuoteDTO: Decodable {
        let q: String
        let a: String
    }

    private struct DummyQuoteDTO: Decodable {
        let quote: String
        let author: String
    }

    static func fetchDailyQuote(forceRefresh: Bool = false) async -> DailyQuote {
        let defaults = UserDefaults.standard
        let df = DateFormatter()
        df.dateFormat = "yyyy-MM-dd"
        let todayKey = df.string(from: .now)

        if !forceRefresh,
           defaults.string(forKey: "dailyQuoteDate") == todayKey,
           let cachedText = defaults.string(forKey: "dailyQuoteText"), !cachedText.isEmpty,
           let cachedAuthor = defaults.string(forKey: "dailyQuoteAuthor"), !cachedAuthor.isEmpty {
            return DailyQuote(text: cachedText, author: cachedAuthor, isLiveFromInternet: true)
        }

        let zen = await fetchZenQuote(random: forceRefresh)
        let dummy = zen == nil ? await fetchDummyQuote() : nil
        if let live = zen ?? dummy {
            defaults.set(todayKey, forKey: "dailyQuoteDate")
            defaults.set(live.text, forKey: "dailyQuoteText")
            defaults.set(live.author, forKey: "dailyQuoteAuthor")
            return live
        }

        let dayOfYear = Calendar.current.ordinality(of: .day, in: .year, for: .now) ?? 0
        return fallbackQuotes[dayOfYear % fallbackQuotes.count]
    }

    private static func fetchZenQuote(random: Bool) async -> DailyQuote? {
        guard let url = URL(string: random ? "https://zenquotes.io/api/random" : "https://zenquotes.io/api/today") else { return nil }
        do {
            let (data, response) = try await URLSession.shared.data(from: url)
            guard (response as? HTTPURLResponse)?.statusCode ?? 500 < 300 else { return nil }
            let items = try JSONDecoder().decode([ZenQuoteDTO].self, from: data)
            guard let first = items.first, !first.q.isEmpty, !first.a.isEmpty else { return nil }
            return DailyQuote(text: first.q, author: first.a, isLiveFromInternet: true)
        } catch {
            return nil
        }
    }

    private static func fetchDummyQuote() async -> DailyQuote? {
        guard let url = URL(string: "https://dummyjson.com/quotes/random") else { return nil }
        do {
            let (data, response) = try await URLSession.shared.data(from: url)
            guard (response as? HTTPURLResponse)?.statusCode ?? 500 < 300 else { return nil }
            let item = try JSONDecoder().decode(DummyQuoteDTO.self, from: data)
            guard !item.quote.isEmpty, !item.author.isEmpty else { return nil }
            return DailyQuote(text: item.quote, author: item.author, isLiveFromInternet: true)
        } catch {
            return nil
        }
    }
}
