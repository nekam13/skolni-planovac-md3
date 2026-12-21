import SwiftUI

/// Prázdniny a svátky: země, oblast, jarní turnus a ruční volno.
struct HolidaySettingsView: View {
    @EnvironmentObject private var store: AppStore

    @State private var showAdd = false
    @State private var name = ""
    @State private var from = Day.today
    @State private var to = Day.today

    private var country: Country { HolidayCatalog.country(store.state.settings.country) }

    private var generated: [Holiday] {
        store.state.holidays.filter { !$0.source.isEmpty }.sorted { $0.from < $1.from }
    }

    private var manual: [Holiday] {
        store.state.holidays.filter { $0.source.isEmpty }.sorted { $0.from < $1.from }
    }

    var body: some View {
        Form {
            Section {
                Picker(L10n.t("settings.country"), selection: Binding(
                    get: { country.id },
                    set: { store.setCountry($0) }
                )) {
                    ForEach(HolidayCatalog.countries) { item in
                        Text(item.label).tag(item.id)
                    }
                }
                Picker(L10n.t("settings.regionField"), selection: Binding(
                    get: { store.state.settings.region },
                    set: { store.setRegion($0) }
                )) {
                    Text(L10n.t("common.all")).tag("")
                    ForEach(country.regions) { region in
                        Text(region.label).tag(region.id)
                    }
                }
                Picker(L10n.t("settings.springTurnus"), selection: Binding(
                    get: { store.state.settings.springTurnus },
                    set: { store.setSpringTurnus($0) }
                )) {
                    Text(L10n.t("settings.springTurnusDefault")).tag(0)
                    ForEach(1...6, id: \.self) { turnus in
                        Text(L10n.f("settings.springTurnusValue", turnus)).tag(turnus)
                    }
                }
                Button {
                    store.reloadHolidays()
                    store.message = L10n.t("settings.saved")
                } label: {
                    Label(L10n.t("settings.reload"), systemImage: "arrow.clockwise")
                }
            } header: {
                Text(L10n.t("settings.region"))
            } footer: {
                Text(L10n.t("settings.holidaysText"))
            }

            Section {
                if manual.isEmpty {
                    Text(L10n.t("settings.noHolidays"))
                        .foregroundStyle(.secondary)
                }
                ForEach(manual) { holiday in
                    HolidayRow(holiday: holiday)
                        .swipeActions(edge: .trailing) {
                            Button(role: .destructive) {
                                store.deleteHoliday(holiday)
                            } label: {
                                Label(L10n.t("common.delete"), systemImage: "trash")
                            }
                        }
                }
                Button {
                    name = ""
                    from = .today
                    to = .today
                    showAdd = true
                } label: {
                    Label(L10n.t("settings.addHoliday"), systemImage: "plus")
                }
            } header: {
                Text(L10n.t("settings.manualHolidays"))
            }

            Section {
                ForEach(generated) { holiday in
                    HolidayRow(holiday: holiday)
                }
            } header: {
                Text(L10n.t("settings.calendarHolidays"))
            } footer: {
                Text("\(generated.count) \(L10n.plural("unit.day", generated.count))")
            }
        }
        .navigationTitle(L10n.t("settings.holidaysTitle"))
        .sheet(isPresented: $showAdd) {
            NavigationStack {
                Form {
                    Section {
                        TextField(L10n.t("settings.holidayName"), text: $name)
                        DatePicker(
                            L10n.t("settings.holidayFrom"),
                            selection: Binding(
                                get: { from.date },
                                set: { from = Day(date: $0); if to < from { to = from } }
                            ),
                            displayedComponents: .date
                        )
                        DatePicker(
                            L10n.t("settings.holidayTo"),
                            selection: Binding(
                                get: { to.date },
                                set: { to = Day(date: $0) }
                            ),
                            in: from.date...,
                            displayedComponents: .date
                        )
                    } footer: {
                        Text(L10n.t("settings.holidayText"))
                    }
                }
                .navigationTitle(L10n.t("settings.addHoliday"))
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button(L10n.t("common.cancel")) { showAdd = false }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button(L10n.t("common.save")) {
                            store.addHoliday(name: name, from: from, to: to)
                            showAdd = false
                        }
                        .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                    }
                }
            }
        }
    }
}

private struct HolidayRow: View {
    let holiday: Holiday

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(holiday.name)
            Text(range)
                .font(.caption)
                .foregroundStyle(.secondary)
        }
    }

    private var range: String {
        guard let start = Day(iso: holiday.from) else { return holiday.from }
        guard holiday.from != holiday.to, let end = Day(iso: holiday.to) else {
            return ScheduleEngine.formattedDate(start)
        }
        return "\(ScheduleEngine.formattedDayMonth(start)) – \(ScheduleEngine.formattedDate(end))"
    }
}
