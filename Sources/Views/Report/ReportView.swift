import SwiftUI
import SwiftData

enum ReportTimeScope: String, CaseIterable, Identifiable {
    case weekly = "Week"
    case monthly = "Month"
    case yearly = "Year"

    var id: String { rawValue }
}

struct ReportView: View {
    @Environment(SubscriptionManager.self) private var subscriptionManager
    @Query(filter: #Predicate<Habit> { !$0.isArchived },
           sort: \Habit.sortOrder)
    private var habits: [Habit]

    @State private var scope: ReportTimeScope = .weekly
    @State private var weekStart = DayKey.weekStart(for: .now)
    @State private var month = DayClock.shared.today
    @State private var year = Calendar.current.component(.year, from: .now)
    @State private var showPaywallSheet = false

    /// How many weeks the trend card looks back.
    private static let trendWeeks = 8
    private let calendar = Calendar.current
    private var today: Date { DayClock.shared.today }
    private var isSubscribed: Bool { subscriptionManager.isSubscribed }

    var body: some View {
        VStack(spacing: 0) {
            ScreenHeader(title: "Report")
            SegmentedControl(
                options: ReportTimeScope.allCases,
                selected: scope,
                label: \.rawValue,
                locked: { $0 == .yearly && !isSubscribed }
            ) { scope = $0 }
                .padding(.horizontal, AppLayout.screenPadding)

            if habits.isEmpty {
                Spacer()
                EmptyState(
                    icon: "chart.bar.fill",
                    title: "Nothing to report yet",
                    message: "Add a habit and check in for a few days to see how you are doing."
                )
                Spacer()
            } else {
                let evaluators = habits.map { HabitDayEvaluator($0, today: today) }
                ScrollView {
                    LazyVStack(spacing: 16) {
                        switch scope {
                        case .weekly: weekReport(evaluators)
                        case .monthly: monthReport(evaluators)
                        case .yearly: yearReport(evaluators)
                        }
                    }
                    .padding(.horizontal, AppLayout.screenPadding)
                    .padding(.top, 6)
                    .padding(.bottom, 24)
                }
            }
        }
        .background(Color.pageGround.ignoresSafeArea())
        .sheet(isPresented: $showPaywallSheet) { SubscriptionPaywallSheet() }
    }

    // MARK: - Shared parts

    private func summaryCard(
        _ tallies: [CompletionTally],
        labels: [String],
        best: Int? = nil,
        bestText: String? = nil
    ) -> some View {
        let total = tallies.reduce(CompletionTally(), +)
        return AppCard(spacing: 16) {
            VStack(alignment: .leading, spacing: 0) {
                Text(percent(total.rate)).text(AppType.figure)
                Text(total.scheduled == 0 ? "No check-ins were due" : "\(total.done) of \(total.scheduled) check-ins done")
                    .text(AppType.label, .secondaryText)
            }
            RateBars(
                rates: tallies.map(\.rate),
                labels: labels,
                color: .cobaltBlue,
                description: zip(labels, tallies).map { "\($0) \(percent($1.rate))" }.joined(separator: ", "),
                highlighted: best
            )
            if let bestText { Text(bestText).text(AppType.label, .secondaryText) }
        }
    }

    private func habitHeading(_ habit: Habit, _ trailing: String) -> some View {
        HStack(spacing: 10) {
            HabitIconTile(habit, size: 30)
            Text(habit.title).text(AppType.bodyStrong).lineLimit(1)
            Spacer(minLength: 0)
            Text(trailing).text(AppType.labelStrong, .secondaryText).fixedSize()
        }
    }

    // MARK: - Week

    private func week(from monday: Date) -> [Date] {
        (0..<7).compactMap { calendar.date(byAdding: .day, value: $0, to: monday) }
    }

    private func moveWeek(_ weeks: Int) {
        if let date = calendar.date(byAdding: .day, value: weeks * 7, to: weekStart) { weekStart = date }
    }

    @ViewBuilder
    private func weekReport(_ evaluators: [HabitDayEvaluator]) -> some View {
        let dates = week(from: weekStart)
        let isThisWeek = weekStart >= DayKey.weekStart(for: today)
        let tallies = dates.map { CompletionTally(evaluators, on: [$0]) }
        // A day with nothing completed is never the "best" one
        let best = tallies.indices.filter { tallies[$0].done > 0 }.max { tallies[$0].rate < tallies[$1].rate }

        PeriodStepper(
            label: isThisWeek ? "This week" : "\(weekStart.written("MMMd")) – \((dates.last ?? weekStart).written("MMMd"))",
            canGoNext: !isThisWeek,
            onPrevious: { moveWeek(-1) },
            onNext: { moveWeek(1) }
        )
        summaryCard(
            tallies,
            labels: weekdayInitials(),
            best: best,
            bestText: best.map { "Best day: \(dates[$0].written("EEEE")), \(percent(tallies[$0].rate))" }
        )
        byHabitCard(evaluators, dates)
        trendsCard(evaluators)
        strengthCard(evaluators)
        milestonesCard(evaluators)
    }

    private func byHabitCard(_ evaluators: [HabitDayEvaluator], _ dates: [Date]) -> some View {
        let initials = weekdayInitials()
        return AppCard(spacing: 16) {
            SectionTitle("By habit")
            ForEach(evaluators, id: \.habit.id) { days in
                let tally = CompletionTally([days], on: dates)
                VStack(spacing: 8) {
                    habitHeading(days.habit, tally.scheduled > 0 ? percent(tally.rate) : "Not due")
                    HStack(spacing: 6) {
                        ForEach(dates.indices, id: \.self) { index in
                            weekCell(days.status(on: dates[index]), color: days.habit.color.color, initial: initials[index])
                        }
                    }
                    .accessibilityElement()
                    .accessibilityLabel("\(tally.done) of \(tally.scheduled) days done")
                }
            }
        }
    }

    private func weekCell(_ status: DayStatus, color: Color, initial: String) -> some View {
        RoundedRectangle(cornerRadius: 10)
            .fill(dayColor(status, color))
            .frame(height: 32)
            .overlay {
                switch status {
                case .completed: Image(systemName: "checkmark").font(.system(size: 13, weight: .bold)).foregroundStyle(.white)
                case .slipped: Image(systemName: "xmark").font(.system(size: 13, weight: .bold)).foregroundStyle(.white)
                default: Text(initial).text(AppType.caption, .mutedText)
                }
            }
    }

    @ViewBuilder
    private func trendsCard(_ evaluators: [HabitDayEvaluator]) -> some View {
        if isSubscribed {
            AppCard(spacing: 18) {
                SectionTitle("Last \(Self.trendWeeks) weeks")
                ForEach(evaluators, id: \.habit.id) { days in
                    let rates = (0..<Self.trendWeeks).reversed().compactMap { back in
                        calendar.date(byAdding: .day, value: -7 * back, to: weekStart).map {
                            CompletionTally([days], on: week(from: $0)).rate
                        }
                    }
                    let sunday = calendar.date(byAdding: .day, value: 6, to: weekStart) ?? weekStart
                    let streak = StreakCalculator.currentStreak(days, asOf: sunday)
                    VStack(spacing: 8) {
                        habitHeading(days.habit, streak > 0 ? "\(streak)-day streak" : "No streak")
                        RateBars(
                            rates: rates,
                            color: days.habit.color.color,
                            description: "Weekly completion: " + rates.map(percent).joined(separator: ", "),
                            height: 44
                        )
                    }
                }
            }
        } else {
            FormPanel {
                NavRow(
                    icon: "chart.line.uptrend.xyaxis",
                    title: "Trends",
                    hint: "How each habit changed over \(Self.trendWeeks) weeks",
                    showsPro: true
                ) { showPaywallSheet = true }
            }
        }
    }

    private func strengthCard(_ evaluators: [HabitDayEvaluator]) -> some View {
        AppCard(spacing: 16) {
            VStack(alignment: .leading, spacing: 0) {
                SectionTitle("Habit strength")
                Text("Grows with every check-in, drops slowly when you miss one").text(AppType.label, .secondaryText)
            }
            ForEach(evaluators, id: \.habit.id) { days in
                let habit = days.habit
                let strength = StreakCalculator.strengthPercentage(days, asOf: today)
                VStack(spacing: 8) {
                    habitHeading(habit, "\(strength)%")
                    ProgressBar(progress: Double(strength) / 100, color: habit.color.color)
                }
                .accessibilityElement(children: .combine)
            }
        }
    }

    private func milestonesCard(_ evaluators: [HabitDayEvaluator]) -> some View {
        let milestones = StreakCalculator.computeMilestones(evaluators, asOf: today)
        return AppCard(spacing: 14) {
            SectionTitle(text: "Milestones") {
                Text("\(milestones.filter(\.isUnlocked).count) of \(milestones.count)").text(AppType.label, .mutedText)
            }
            ForEach(milestones) { milestone in
                HStack(spacing: 12) {
                    IconTile(
                        icon: milestone.isUnlocked ? "trophy.fill" : "lock.fill",
                        tint: milestone.isUnlocked ? HabitColor.amber.color : .mutedText,
                        size: 40
                    )
                    VStack(alignment: .leading, spacing: 0) {
                        Text(milestone.title).text(AppType.bodyStrong, milestone.isUnlocked ? .primaryText : .secondaryText)
                        Text(milestone.subtitle).text(AppType.label, .mutedText)
                    }
                    Spacer(minLength: 0)
                    if milestone.isUnlocked {
                        Image(systemName: "checkmark.circle.fill")
                            .font(.system(size: 20))
                            .foregroundStyle(Color.positiveGreen)
                            .accessibilityLabel("Reached")
                    }
                }
                .accessibilityElement(children: .combine)
            }
        }
    }

    // MARK: - Month

    private func days(inMonthOf date: Date) -> [Date] {
        guard let interval = calendar.dateInterval(of: .month, for: date),
              let count = calendar.range(of: .day, in: .month, for: date)?.count else { return [] }
        return (0..<count).compactMap { calendar.date(byAdding: .day, value: $0, to: interval.start) }
    }

    private func moveMonth(_ months: Int) {
        if let date = calendar.date(byAdding: .month, value: months, to: month) { month = date }
    }

    @ViewBuilder
    private func monthReport(_ evaluators: [HabitDayEvaluator]) -> some View {
        let dates = days(inMonthOf: month)
        // Days 29-31 get their own bar instead of being dropped
        let parts = stride(from: 0, to: dates.count, by: 7).map { Array(dates[$0..<min($0 + 7, dates.count)]) }

        PeriodStepper(
            label: month.written("LLLLyyyy"),
            canGoNext: !calendar.isDate(month, equalTo: today, toGranularity: .month),
            onPrevious: { moveMonth(-1) },
            onNext: { moveMonth(1) }
        )
        summaryCard(
            parts.map { CompletionTally(evaluators, on: $0) },
            labels: parts.map { part in
                let first = calendar.component(.day, from: part[0])
                return part.count == 1 ? "\(first)" : "\(first)–\(first + part.count - 1)"
            }
        )
        LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible())], spacing: 12) {
            ForEach(evaluators, id: \.habit.id) { monthCard($0, dates) }
        }
    }

    private func monthCard(_ days: HabitDayEvaluator, _ dates: [Date]) -> some View {
        let tally = CompletionTally([days], on: dates)
        let leading = dates.first.map { (calendar.component(.weekday, from: $0) + 5) % 7 } ?? 0
        // Always six rows, so cards next to each other are equally tall
        let cells: [DayStatus?] = Array(repeating: nil, count: leading) + dates.map { days.status(on: $0) }
        let padded = cells + Array(repeating: nil, count: max(0, 42 - cells.count))
        return AppCard(padding: 14, spacing: 12) {
            HStack(spacing: 8) {
                HabitIconTile(days.habit, size: 28)
                Text(days.habit.title).text(AppType.labelStrong).lineLimit(1)
            }
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 7), spacing: 4) {
                ForEach(padded.indices, id: \.self) { index in
                    RoundedRectangle(cornerRadius: 5)
                        .fill(dayColor(padded[index], days.habit.color.color))
                        .aspectRatio(1, contentMode: .fit)
                }
            }
            .accessibilityElement()
            .accessibilityLabel("\(tally.done) of \(tally.scheduled) days done")
            Text(tally.scheduled > 0 ? "\(percent(tally.rate)), \(dayCount(tally.done))" : "Not due")
                .text(AppType.label, .secondaryText)
                .lineLimit(1)
        }
    }

    // MARK: - Year

    @ViewBuilder
    private func yearReport(_ evaluators: [HabitDayEvaluator]) -> some View {
        if isSubscribed {
            PeriodStepper(
                label: String(year),
                canGoNext: year < calendar.component(.year, from: today),
                onPrevious: { year -= 1 },
                onNext: { year += 1 }
            )
            let months = (1...12).compactMap { calendar.date(from: DateComponents(year: year, month: $0, day: 1)) }
            summaryCard(
                months.map { CompletionTally(evaluators, on: days(inMonthOf: $0)) },
                labels: calendar.veryShortStandaloneMonthSymbols
            )
            ForEach(evaluators, id: \.habit.id) { yearCard($0, months) }
        } else {
            AppCard(padding: 0) {
                EmptyState(
                    icon: "calendar",
                    title: "See your whole year",
                    message: "Every check-in of the year on one page, month by month and habit by habit. Part of HabitTracker Pro.",
                    actionLabel: "See Pro"
                ) { showPaywallSheet = true }
            }
            .padding(.top, 10)
        }
    }

    private func yearCard(_ days: HabitDayEvaluator, _ months: [Date]) -> some View {
        // Two halves of the year, because one row of 53 weeks would be too small to read
        let halves = [Array(months.prefix(6)), Array(months.suffix(6))].map { half -> (months: [Date], weeks: [[DayStatus?]]) in
            guard let first = half.first, let last = half.last.flatMap({ self.days(inMonthOf: $0).last }) else { return (half, []) }
            return (half, statusWeeks(days, from: first, to: last))
        }
        let tally = CompletionTally(halves.flatMap(\.weeks).flatMap { $0 }.compactMap { $0 })
        return AppCard(spacing: 12) {
            habitHeading(days.habit, "\(percent(tally.rate)), \(dayCount(tally.done))")
            ForEach(halves.indices, id: \.self) { index in
                VStack(spacing: 4) {
                    HStack(spacing: 0) {
                        ForEach(halves[index].months, id: \.self) { month in
                            Text(month.written("LLL"))
                                .text(AppType.caption, .mutedText)
                                .lineLimit(1)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                    }
                    HeatGrid(
                        weeks: halves[index].weeks,
                        color: days.habit.color.color,
                        description: "Check-ins from \(halves[index].months.first?.written("LLLL") ?? "")"
                    )
                }
            }
        }
    }
}

#Preview {
    ReportView()
        .modelContainer(for: [Habit.self, HabitLog.self], inMemory: true)
        .environment(SubscriptionManager())
}
