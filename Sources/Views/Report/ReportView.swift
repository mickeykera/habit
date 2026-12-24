import SwiftUI
import SwiftData

enum ReportTimeScope: String, CaseIterable, Identifiable {
    case weekly = "Weekly"
    case monthly = "Monthly"
    case yearly = "Yearly"

    var id: String { rawValue }
}

struct ReportView: View {
    @Environment(\.modelContext) private var modelContext
    @Environment(SubscriptionManager.self) private var subscriptionManager
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Namespace private var reportScopeNamespace
    @Query(filter: #Predicate<Habit> { !$0.isArchived },
           sort: \Habit.sortOrder)
    private var habits: [Habit]

    @State private var selectedScope: ReportTimeScope = .weekly
    @State private var selectedWeekStart: Date = Self.mondayOfCurrentWeek()
    @State private var selectedMonth: Date = .now
    @State private var selectedYear: Int = Calendar.current.component(.year, from: .now)
    @State private var showPaywallSheet = false

    private let calendar: Calendar = {
        var cal = Calendar.current
        cal.firstWeekday = 2 // Monday start
        return cal
    }()

    private let dayLabels = ["M", "T", "W", "T", "F", "S", "S"]

    var body: some View {
        VStack(spacing: 0) {
            topSegmentedSwitcher
                .padding(.horizontal, 16)
                .padding(.top, 14)
                .padding(.bottom, 8)

            ScrollView {
                VStack(spacing: 16) {
                    switch selectedScope {
                    case .weekly:
                        weeklyReportSection
                    case .monthly:
                        monthlyReportSection
                    case .yearly:
                        yearlyReportSection
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 12)
                .padding(.bottom, 96)
            }
        }
        .background(Color.pageGround.ignoresSafeArea())
        .sheet(isPresented: $showPaywallSheet) {
            SubscriptionPaywallSheet()
        }
    }

    private var evaluators: [HabitDayEvaluator] {
        habits.map { HabitDayEvaluator(habit: $0, logs: $0.logs) }
    }

    // MARK: - Top Pill Segmented Switcher
    private var topSegmentedSwitcher: some View {
        HStack(spacing: 4) {
            ForEach(ReportTimeScope.allCases) { scope in
                let isSelected = selectedScope == scope
                let label = (scope == .yearly && !subscriptionManager.isSubscribed) ? "Yearly · Pro" : scope.rawValue
                Button {
                    withAnimation(reduceMotion ? .none : .snappySpring) {
                        selectedScope = scope
                    }
                } label: {
                    Text(label)
                        .font(.hostGrotesk(isSelected ? .semibold : .medium, size: 13))
                        .foregroundStyle(isSelected ? Color.cobaltLabel : Color.primaryText)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background {
                            if isSelected {
                                Capsule()
                                    .fill(Color.cobaltBlue)
                                    .matchedGeometryEffect(id: "reportScopePill", in: reportScopeNamespace)
                            }
                        }
                }
                .buttonStyle(AppPillButtonStyle())
            }
        }
        .padding(4)
        .background(Color.cardSurface)
        .clipShape(Capsule())
    }

    // MARK: - Hero Summary Card

    private func heroSummaryCard(eyebrow: String, percent: Int, subtitle: String, bars: [Double], labels: [String]) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                VStack(alignment: .leading, spacing: 4) {
                    Text(eyebrow)
                        .font(.hostGrotesk(.bold, size: 10))
                        .foregroundStyle(Color.electricBlueBright)

                    Text("\(percent)%")
                        .font(.hostGrotesk(.bold, size: 30))
                        .monospacedDigit()
                        .contentTransition(.numericText())
                        .foregroundStyle(Color.inverseText)

                    Text(subtitle)
                        .font(.hostGrotesk(.regular, size: 12))
                        .foregroundStyle(Color.inverseText.opacity(0.78))
                }

                Spacer()

                ZStack {
                    Circle()
                        .stroke(Color.navyTrack, lineWidth: 6)
                        .frame(width: 56, height: 56)

                    Circle()
                        .trim(from: 0, to: CGFloat(min(max(percent, 0), 100)) / 100.0)
                        .stroke(Color.electricBlueBright, style: StrokeStyle(lineWidth: 6, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                        .frame(width: 56, height: 56)
                        .animation(.snappySpring, value: percent)

                    Text("\(percent)%")
                        .font(.hostGrotesk(.bold, size: 12))
                        .monospacedDigit()
                        .foregroundStyle(Color.inverseText)
                }
            }

            if !bars.isEmpty {
                HStack(alignment: .bottom, spacing: 6) {
                    ForEach(Array(bars.enumerated()), id: \.offset) { idx, ratio in
                        VStack(spacing: 4) {
                            GeometryReader { geo in
                                ZStack(alignment: .bottom) {
                                    RoundedRectangle(cornerRadius: 4)
                                        .fill(Color.navyElevated)
                                    RoundedRectangle(cornerRadius: 4)
                                        .fill(ratio > 0 ? Color.electricBlueBright : Color.navyTrack)
                                        .frame(height: max(3, geo.size.height * CGFloat(min(max(ratio, 0), 1))))
                                        .animation(.snappySpring, value: ratio)
                                }
                            }
                            .frame(height: 44)

                            Text(idx < labels.count ? labels[idx] : "")
                                .font(.hostGrotesk(.medium, size: 10))
                                .foregroundStyle(Color.inverseText.opacity(0.75))
                        }
                    }
                }
            }
        }
        .padding(16)
        .background(Color.navySurface)
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.navyTrack, lineWidth: 1))
    }

    // MARK: 1. WEEKLY REPORT

    private var weeklyReportSection: some View {
        let weekDates = generateWeekDates()
        let stats = computeWeeklyStats(weekDates: weekDates)
        let evaluators = self.evaluators
        let dailyBars = weekDates.map { CompletionTally(evaluators, on: [$0]).rate }

        return VStack(spacing: 16) {
            dateNavHeader(title: weekRangeString, onPrev: { changeWeek(by: -1) }, onNext: { changeWeek(by: 1) })

            heroSummaryCard(
                eyebrow: "WEEKLY SUMMARY",
                percent: stats.metPercent,
                subtitle: "\(stats.totalDone) of \(stats.totalScheduled) check-ins completed",
                bars: dailyBars,
                labels: dayLabels
            )

            if habits.isEmpty {
                emptyHabitsCard
            } else {
                weeklyMatrixCard(weekDates: weekDates)
                HStack(spacing: 8) {
                    kpiFooterCell(title: "Met %", value: "\(stats.metPercent)%")
                    kpiFooterCell(title: "Best Day", value: stats.bestDay.map { String($0.name.prefix(3)) } ?? "—")
                    kpiFooterCell(title: "Total Done", value: "\(stats.totalDone)")
                    kpiFooterCell(title: "Best Streak", value: "\(stats.bestStreak)d")
                }
                habitReportsCard(dates: weekDates)
                milestonesAndStrengthCard
            }
        }
    }

    private func weeklyMatrixCard(weekDates: [Date]) -> some View {
        VStack(spacing: 0) {
            HStack(spacing: 0) {
                Text("Habit")
                    .font(.hostGrotesk(.semibold, size: 12))
                    .foregroundStyle(Color.mutedText)
                    .frame(maxWidth: .infinity, alignment: .leading)

                ForEach(0..<7, id: \.self) { i in
                    Text(dayLabels[i])
                        .font(.hostGrotesk(.semibold, size: 11))
                        .foregroundStyle(Color.mutedText)
                        .frame(width: 28)
                }

                Text("Rate")
                    .font(.hostGrotesk(.semibold, size: 11))
                    .foregroundStyle(Color.mutedText)
                    .frame(width: 44, alignment: .trailing)
            }
            .padding(.bottom, 10)

            ForEach(habits) { habit in
                let evaluator = HabitDayEvaluator(habit: habit, logs: habit.logs)
                let states = weekDates.map { evaluator.status(on: $0) }
                let tally = CompletionTally(states)

                HStack(spacing: 0) {
                    HStack(spacing: 6) {
                        if let emoji = habit.customEmoji {
                            Text(emoji).font(.system(size: 13))
                        } else {
                            Image(systemName: habit.iconName)
                                .font(.system(size: 12))
                                .foregroundStyle(Color.cobaltBlue)
                        }
                        Text(habit.title)
                            .font(.hostGrotesk(.regular, size: 13))
                            .foregroundStyle(Color.primaryText)
                            .lineLimit(1)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)

                    ForEach(0..<7, id: \.self) { idx in
                        cellBadge(for: states[idx])
                            .frame(width: 28)
                    }

                    Text(tally.scheduled > 0 ? "\(tally.percent)%" : "—")
                        .font(.hostGrotesk(.semibold, size: 11))
                        .monospacedDigit()
                        .foregroundStyle(tally.isPerfect ? Color.cobaltBlue : Color.secondaryText)
                        .frame(width: 44, alignment: .trailing)
                }
                .padding(.vertical, 8)
            }

            let bestDay = computeBestDay(weekDates: weekDates)
            HStack {
                Text("Best Day · \(bestDay?.name ?? "—")")
                    .font(.hostGrotesk(.medium, size: 13))
                    .foregroundStyle(Color.primaryText)
                Spacer()
                Text("\(Int(((bestDay?.rate ?? 0) * 100).rounded()))% completed")
                    .font(.hostGrotesk(.semibold, size: 12))
                    .monospacedDigit()
                    .foregroundStyle(Color.cobaltBlue)
            }
            .padding(10)
            .background(Color.pageGround)
            .clipShape(RoundedRectangle(cornerRadius: 8))
            .padding(.top, 10)
        }
        .padding(14)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.hairline, lineWidth: 1))
    }

    @ViewBuilder
    private func cellBadge(for state: DayStatus) -> some View {
        switch state {
        case .completed:
            RoundedRectangle(cornerRadius: 4)
                .fill(Color.cobaltBlue)
                .frame(width: 17, height: 17)
                .overlay(Image(systemName: "checkmark").font(.system(size: 9, weight: .bold)).foregroundStyle(Color.cobaltLabel))
        case .slipped:
            RoundedRectangle(cornerRadius: 4)
                .fill(Color.red)
                .frame(width: 17, height: 17)
                .overlay(Image(systemName: "xmark").font(.system(size: 9, weight: .bold)).foregroundStyle(Color.cobaltLabel))
        case .missed:
            RoundedRectangle(cornerRadius: 4)
                .fill(Color.pageGround)
                .frame(width: 17, height: 17)
                .overlay(RoundedRectangle(cornerRadius: 4).stroke(Color.hairline, lineWidth: 1))
        case .skipped:
            Text("»")
                .font(.system(size: 12))
                .foregroundStyle(Color.mutedText)
        case .notScheduled:
            Text("—")
                .font(.system(size: 11))
                .foregroundStyle(Color.mutedText.opacity(0.6))
        }
    }

    private func habitReportsCard(dates: [Date]) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Label(
                    subscriptionManager.isSubscribed ? "Habit Reports & Charts" : "Habit Reports & More Charts · PRO",
                    systemImage: "chart.xyaxis.line"
                )
                .font(.hostGrotesk(.semibold, size: 14))
                .foregroundStyle(Color.primaryText)

                Spacer()

                if !subscriptionManager.isSubscribed {
                    Image(systemName: "lock.fill")
                        .font(.system(size: 13))
                        .foregroundStyle(Color.cobaltBlue)
                }
            }

            if !subscriptionManager.isSubscribed {
                Text("Upgrade to Pro to unlock per-habit trend lines, ring charts, and detailed completion reports.")
                    .font(.hostGrotesk(.regular, size: 12))
                    .foregroundStyle(Color.secondaryText)

                Button {
                    showPaywallSheet = true
                } label: {
                    Text("Unlock Habit Reports")
                        .font(.hostGrotesk(.semibold, size: 12))
                        .foregroundStyle(Color.cobaltLabel)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        .background(Color.cobaltBlue)
                        .clipShape(Capsule())
                }
                .buttonStyle(.plain)
            } else {
                ForEach(habits) { habit in
                    let tally = CompletionTally([HabitDayEvaluator(habit: habit, logs: habit.logs)], on: dates)
                    let streak = StreakCalculator.currentStreak(for: habit, asOf: dates.last ?? .now, logs: habit.logs)
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(habit.title)
                                .font(.hostGrotesk(.semibold, size: 13))
                                .foregroundStyle(Color.primaryText)
                            Text("\(tally.done)/\(tally.scheduled) days · \(streak)d streak · \(habit.chartType.capitalized) chart")
                                .font(.hostGrotesk(.regular, size: 11))
                                .foregroundStyle(Color.mutedText)
                        }
                        Spacer()
                        Text("\(tally.percent)%")
                            .font(.hostGrotesk(.bold, size: 13))
                            .monospacedDigit()
                            .foregroundStyle(Color.cobaltBlue)
                    }
                    .padding(.vertical, 4)
                }
            }
        }
        .padding(14)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.hairline, lineWidth: 1))
    }

    // MARK: 2. MONTHLY REPORT

    private var monthlyReportSection: some View {
        let daysInMonth = calendar.range(of: .day, in: .month, for: selectedMonth)?.count ?? 30
        let monthDates = (1...daysInMonth).compactMap { d -> Date? in
            var comps = calendar.dateComponents([.year, .month], from: selectedMonth)
            comps.day = d
            return calendar.date(from: comps)
        }
        let evaluators = self.evaluators
        let monthTally = CompletionTally(evaluators, on: monthDates)
        // Days 29-31 get their own bar instead of being dropped
        let weekBars = stride(from: 0, to: monthDates.count, by: 7).map { start in
            CompletionTally(evaluators, on: Array(monthDates[start..<min(start + 7, monthDates.count)])).rate
        }

        return VStack(spacing: 16) {
            dateNavHeader(title: monthYearHeaderString, onPrev: { changeMonth(by: -1) }, onNext: { changeMonth(by: 1) })

            heroSummaryCard(
                eyebrow: "MONTHLY OVERVIEW",
                percent: monthTally.percent,
                subtitle: "\(monthTally.done) completed check-ins across \(daysInMonth) days",
                bars: weekBars,
                labels: weekBars.indices.map { "W\($0 + 1)" }
            )

            if habits.isEmpty {
                emptyHabitsCard
            } else {
                let columns = [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)]
                LazyVGrid(columns: columns, spacing: 12) {
                    ForEach(habits) { habit in
                        miniMonthlyCard(for: habit)
                    }
                }
            }
        }
    }

    private func miniMonthlyCard(for habit: Habit) -> some View {
        let daysInMonth = calendar.range(of: .day, in: .month, for: selectedMonth)?.count ?? 30
        let evaluator = HabitDayEvaluator(habit: habit, logs: habit.logs)
        let daysData = (1...daysInMonth).compactMap { day -> (day: Int, state: DayStatus)? in
            var comps = calendar.dateComponents([.year, .month], from: selectedMonth)
            comps.day = day
            return calendar.date(from: comps).map { (day: day, state: evaluator.status(on: $0)) }
        }
        let tally = CompletionTally(daysData.map(\.state))

        return VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 6) {
                if let emoji = habit.customEmoji {
                    Text(emoji).font(.system(size: 13))
                } else {
                    Image(systemName: habit.iconName)
                        .font(.system(size: 13))
                        .foregroundStyle(Color.cobaltBlue)
                }

                Text(habit.title)
                    .font(.hostGrotesk(.semibold, size: 13))
                    .foregroundStyle(Color.primaryText)
                    .lineLimit(1)

                Spacer()

                if tally.isPerfect {
                    Text("PERFECT")
                        .font(.hostGrotesk(.bold, size: 9))
                        .foregroundStyle(Color.cobaltLabel)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(Color.cobaltBlue)
                        .clipShape(Capsule())
                }
            }

            let gridCols = Array(repeating: GridItem(.flexible(), spacing: 3), count: 7)
            LazyVGrid(columns: gridCols, spacing: 3) {
                ForEach(daysData, id: \.day) { item in
                    ZStack {
                        RoundedRectangle(cornerRadius: 3)
                            .fill(
                                item.state == .completed ? Color.cobaltBlue :
                                (item.state == .slipped ? Color.red :
                                 (item.state == .missed ? Color.pageGround :
                                  (item.state == .skipped ? Color.hairline : Color.clear)))
                            )
                            .frame(height: 15)

                        Text("\(item.day)")
                            .font(.system(size: 8, weight: .medium))
                            .monospacedDigit()
                            .foregroundStyle((item.state == .completed || item.state == .slipped) ? Color.cobaltLabel : Color.mutedText)
                    }
                }
            }

            HStack {
                Text("\(tally.percent)%")
                    .font(.hostGrotesk(.bold, size: 14))
                    .monospacedDigit()
                    .foregroundStyle(Color.cobaltBlue)
                Spacer()
                Text("\(tally.done)d done")
                    .font(.hostGrotesk(.medium, size: 11))
                    .monospacedDigit()
                    .foregroundStyle(Color.secondaryText)
            }
        }
        .padding(12)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 10))
        .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.hairline, lineWidth: 1))
    }

    // MARK: 3. YEARLY REPORT (Pro)

    private var yearlyReportSection: some View {
        VStack(spacing: 16) {
            if !subscriptionManager.isSubscribed {
                VStack(spacing: 14) {
                    ZStack {
                        Circle()
                            .fill(Color.cobaltBlue.opacity(0.12))
                            .frame(width: 54, height: 54)
                        Image(systemName: "crown.fill")
                            .font(.system(size: 24))
                            .foregroundStyle(Color.cobaltBlue)
                    }

                    Text("Yearly Chart & Habit Reports")
                        .font(.hostGrotesk(.bold, size: 18))
                        .foregroundStyle(Color.primaryText)

                    Text("Unlock 52-week contribution heatmaps, annual habit reports, and full-year consistency metrics with HabitTracker Pro.")
                        .font(.hostGrotesk(.regular, size: 13))
                        .foregroundStyle(Color.secondaryText)
                        .multilineTextAlignment(.center)

                    Button {
                        showPaywallSheet = true
                    } label: {
                        Text("Unlock with HabitTracker Pro")
                            .font(.hostGrotesk(.semibold, size: 14))
                            .foregroundStyle(Color.cobaltLabel)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 12)
                            .background(Color.cobaltBlue)
                            .clipShape(Capsule())
                    }
                    .buttonStyle(AppPillButtonStyle())
                }
                .padding(22)
                .background(Color.cardSurface)
                .clipShape(RoundedRectangle(cornerRadius: 14))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color.hairline, lineWidth: 1))
            } else {
                dateNavHeader(title: "\(selectedYear)", onPrev: { selectedYear -= 1 }, onNext: { selectedYear += 1 })

                if habits.isEmpty {
                    emptyHabitsCard
                } else {
                    VStack(spacing: 14) {
                        ForEach(habits) { habit in
                            yearlyHabitCard(for: habit)
                        }
                    }
                }
            }
        }
    }

    private func yearlyHabitCard(for habit: Habit) -> some View {
        let stats = computeYearlyStats(for: habit, year: selectedYear)

        return VStack(alignment: .leading, spacing: 12) {
            HStack {
                HStack(spacing: 8) {
                    if let emoji = habit.customEmoji {
                        Text(emoji).font(.system(size: 15))
                    } else {
                        Image(systemName: habit.iconName)
                            .font(.system(size: 15))
                            .foregroundStyle(Color.cobaltBlue)
                    }
                    Text(habit.title)
                        .font(.hostGrotesk(.semibold, size: 15))
                        .foregroundStyle(Color.primaryText)
                        .lineLimit(1)
                }

                Spacer()

                HStack(spacing: 6) {
                    Text("\(String(format: "%.1f", stats.tally.rate * 100))%")
                        .font(.hostGrotesk(.bold, size: 15))
                        .monospacedDigit()
                        .foregroundStyle(Color.cobaltBlue)
                    Text("·").foregroundStyle(Color.mutedText)
                    Text("\(stats.tally.done)D")
                        .font(.hostGrotesk(.semibold, size: 13))
                        .monospacedDigit()
                        .foregroundStyle(Color.secondaryText)
                }
            }

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 3) {
                    ForEach(stats.weeks.indices, id: \.self) { weekIndex in
                        VStack(spacing: 3) {
                            ForEach(0..<7, id: \.self) { dayOfWeek in
                                RoundedRectangle(cornerRadius: 2)
                                    .fill(yearCellColor(stats.weeks[weekIndex][dayOfWeek]))
                                    .frame(width: 9, height: 9)
                            }
                        }
                    }
                }
                .padding(.vertical, 2)
            }
        }
        .padding(14)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 10))
        .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.hairline, lineWidth: 1))
    }

    // MARK: - Helpers

    private func dateNavHeader(title: String, onPrev: @escaping () -> Void, onNext: @escaping () -> Void) -> some View {
        HStack {
            Button(action: onPrev) {
                Image(systemName: "chevron.left")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(Color.primaryText)
                    .frame(width: 32, height: 32)
                    .background(Circle().fill(Color.cardSurface))
            }
            .buttonStyle(AppPillButtonStyle())

            Spacer()

            Text(title)
                .font(.hostGrotesk(.semibold, size: 15))
                .monospacedDigit()
                .foregroundStyle(Color.primaryText)

            Spacer()

            Button(action: onNext) {
                Image(systemName: "chevron.right")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(Color.primaryText)
                    .frame(width: 32, height: 32)
                    .background(Circle().fill(Color.cardSurface))
            }
            .buttonStyle(AppPillButtonStyle())
        }
    }

    private func kpiFooterCell(title: String, value: String) -> some View {
        VStack(spacing: 4) {
            Text(value)
                .font(.hostGrotesk(.bold, size: 17))
                .monospacedDigit()
                .foregroundStyle(Color.cobaltBlue)
            Text(title)
                .font(.hostGrotesk(.regular, size: 11))
                .foregroundStyle(Color.mutedText)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 12)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 10))
        .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.hairline, lineWidth: 1))
    }

    private var emptyHabitsCard: some View {
        VStack(spacing: 10) {
            EmptyHabitsIllustration(size: 88)
            Text("No active habits")
                .font(.hostGrotesk(.medium, size: 16))
                .foregroundStyle(Color.secondaryText)
            Text("Create habits in the Today tab to view reports.")
                .font(.hostGrotesk(.regular, size: 13))
                .foregroundStyle(Color.mutedText)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 32)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 10))
    }

    private static func mondayOfCurrentWeek() -> Date {
        var cal = Calendar.current
        cal.firstWeekday = 2
        let today = cal.startOfDay(for: Date.now)
        let weekday = cal.component(.weekday, from: today)
        let offset = (weekday + 5) % 7
        return cal.date(byAdding: .day, value: -offset, to: today) ?? today
    }

    private var weekRangeString: String {
        guard let weekEnd = calendar.date(byAdding: .day, value: 6, to: selectedWeekStart) else { return "" }
        let formatter = DateFormatter()
        formatter.dateFormat = "dd/MM"
        return "\(formatter.string(from: selectedWeekStart)) – \(formatter.string(from: weekEnd))"
    }

    private var monthYearHeaderString: String {
        let formatter = DateFormatter()
        formatter.dateFormat = "MMMM yyyy"
        return formatter.string(from: selectedMonth)
    }

    private func changeWeek(by amount: Int) {
        if let newDate = calendar.date(byAdding: .day, value: amount * 7, to: selectedWeekStart) {
            withAnimation(.snappySpring) { selectedWeekStart = newDate }
        }
    }

    private func changeMonth(by amount: Int) {
        if let newDate = calendar.date(byAdding: .month, value: amount, to: selectedMonth) {
            withAnimation(.snappySpring) { selectedMonth = newDate }
        }
    }

    private func generateWeekDates() -> [Date] {
        (0..<7).compactMap { calendar.date(byAdding: .day, value: $0, to: selectedWeekStart) }
    }

    private struct BestDayInfo {
        let name: String
        let rate: Double
    }

    /// The day with the highest completion rate, or nil when nothing was completed that week.
    private func computeBestDay(weekDates: [Date]) -> BestDayInfo? {
        let evaluators = self.evaluators
        let dayFullNames = ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"]
        var best: BestDayInfo?
        for (name, date) in zip(dayFullNames, weekDates) {
            let rate = CompletionTally(evaluators, on: [date]).rate
            if rate > (best?.rate ?? 0) {
                best = BestDayInfo(name: name, rate: rate)
            }
        }
        return best
    }

    private struct WeeklyKpis {
        let metPercent: Int
        let bestDay: BestDayInfo?
        let totalDone: Int
        let totalScheduled: Int
        let bestStreak: Int
    }

    private func computeWeeklyStats(weekDates: [Date]) -> WeeklyKpis {
        let tally = CompletionTally(evaluators, on: weekDates)
        let end = weekDates.last ?? .now
        return WeeklyKpis(
            metPercent: tally.percent,
            bestDay: computeBestDay(weekDates: weekDates),
            totalDone: tally.done,
            totalScheduled: tally.scheduled,
            bestStreak: habits.map { StreakCalculator.bestStreak(for: $0, asOf: end, logs: $0.logs) }.max() ?? 0
        )
    }

    private struct YearlyStats {
        let tally: CompletionTally
        /// Whole Monday-based weeks covering the year; nil marks days of the neighbouring years.
        let weeks: [[DayStatus?]]
    }

    private func computeYearlyStats(for habit: Habit, year: Int) -> YearlyStats {
        guard let yearStart = calendar.date(from: DateComponents(year: year, month: 1, day: 1)),
              let yearEnd = calendar.date(from: DateComponents(year: year + 1, month: 1, day: 1)) else {
            return YearlyStats(tally: CompletionTally(), weeks: [])
        }

        let evaluator = HabitDayEvaluator(habit: habit, logs: habit.logs)
        var weeks: [[DayStatus?]] = []
        var monday = DayKey.weekStart(for: yearStart)
        while monday < yearEnd {
            weeks.append((0..<7).map { offset -> DayStatus? in
                guard let date = calendar.date(byAdding: .day, value: offset, to: monday),
                      date >= yearStart, date < yearEnd else { return nil }
                return evaluator.status(on: date)
            })
            guard let next = calendar.date(byAdding: .day, value: 7, to: monday) else { break }
            monday = next
        }

        return YearlyStats(tally: CompletionTally(weeks.flatMap { $0 }.compactMap { $0 }), weeks: weeks)
    }

    private func yearCellColor(_ status: DayStatus?) -> Color {
        switch status {
        case .completed: Color.cobaltBlue
        case .slipped: Color.red
        case .skipped: Color.hairline
        case .missed, .notScheduled: Color.pageGround
        case nil: Color.clear
        }
    }

    private var milestonesAndStrengthCard: some View {
        let milestones = StreakCalculator.computeMilestones(habits: habits, asOf: .now)
        return VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 6) {
                Image(systemName: "trophy.fill")
                    .font(.system(size: 13))
                    .foregroundStyle(Color.cobaltBlue)
                Text("Habit Strength & Milestones")
                    .font(.hostGrotesk(.semibold, size: 14))
                    .foregroundStyle(Color.primaryText)
            }

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(milestones) { badge in
                        VStack(alignment: .leading, spacing: 3) {
                            Text(badge.isUnlocked ? "★ \(badge.title)" : badge.title)
                                .font(.hostGrotesk(.semibold, size: 12))
                                .foregroundStyle(badge.isUnlocked ? Color.cobaltBlue : Color.mutedText)
                                .lineLimit(1)

                            Text(badge.subtitle)
                                .font(.hostGrotesk(.regular, size: 10))
                                .foregroundStyle(Color.secondaryText)
                                .lineLimit(2)
                        }
                        .frame(width: 118, alignment: .leading)
                        .padding(10)
                        .background(badge.isUnlocked ? Color.cobaltBlue.opacity(0.10) : Color.pageGround)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                        .overlay(
                            RoundedRectangle(cornerRadius: 10)
                                .stroke(badge.isUnlocked ? Color.cobaltBlue.opacity(0.35) : Color.hairline, lineWidth: 1)
                        )
                    }
                }
            }

            if !habits.isEmpty {
                Divider()
                VStack(spacing: 8) {
                    ForEach(habits) { habit in
                        let strength = StreakCalculator.strengthPercentage(for: habit, asOf: .now, logs: habit.logs)
                        HStack(spacing: 10) {
                            Text(habit.title)
                                .font(.hostGrotesk(.medium, size: 12))
                                .foregroundStyle(Color.primaryText)
                                .lineLimit(1)
                                .frame(width: 110, alignment: .leading)

                            GeometryReader { geo in
                                ZStack(alignment: .leading) {
                                    Capsule()
                                        .fill(Color.pageGround)
                                    Capsule()
                                        .fill(strength >= 70 ? Color.cobaltBlue : Color.cobaltBlue.opacity(0.55))
                                        .frame(width: max(4, geo.size.width * CGFloat(strength) / 100.0))
                                }
                            }
                            .frame(height: 7)

                            Text("\(strength)%")
                                .font(.hostGrotesk(.semibold, size: 11))
                                .monospacedDigit()
                                .foregroundStyle(Color.cobaltBlue)
                                .frame(width: 36, alignment: .trailing)
                        }
                    }
                }
            }
        }
        .padding(14)
        .background(Color.cardSurface)
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.hairline, lineWidth: 1))
    }
}

#Preview {
    ReportView()
        .modelContainer(for: [Habit.self, HabitLog.self], inMemory: true)
        .environment(SubscriptionManager())
}
