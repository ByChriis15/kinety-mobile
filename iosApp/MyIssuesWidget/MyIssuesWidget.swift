import WidgetKit
import SwiftUI

private let kinetyAppGroupId = "group.com.seally.kinety"
private let kinetyIssuesKey = "kinety_widget_issues_json"

struct WidgetIssueItem: Codable, Identifiable {
    let id: String
    let code: String
    let title: String
    let status: String
    let statusRaw: String?
    let priority: String?
}

struct KinetyIssuesEntry: TimelineEntry {
    let date: Date
    let issues: [WidgetIssueItem]
}

struct KinetyIssuesProvider: TimelineProvider {
    func placeholder(in context: Context) -> KinetyIssuesEntry {
        KinetyIssuesEntry(
            date: Date(),
            issues: [
                WidgetIssueItem(id: "1", code: "KIN-12", title: "Revisar flujo de onboarding", status: "En progreso", statusRaw: "in_progress", priority: "high"),
                WidgetIssueItem(id: "2", code: "KIN-18", title: "Ajustar alertas de tickets", status: "Por hacer", statusRaw: "todo", priority: "medium")
            ]
        )
    }

    func getSnapshot(in context: Context, completion: @escaping (KinetyIssuesEntry) -> Void) {
        completion(KinetyIssuesEntry(date: Date(), issues: loadIssues()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<KinetyIssuesEntry>) -> Void) {
        let entry = KinetyIssuesEntry(date: Date(), issues: loadIssues())
        let nextUpdate = Calendar.current.date(byAdding: .minute, value: 30, to: Date()) ?? Date().addingTimeInterval(1800)
        completion(Timeline(entries: [entry], policy: .after(nextUpdate)))
    }

    private func loadIssues() -> [WidgetIssueItem] {
        guard let defaults = UserDefaults(suiteName: kinetyAppGroupId),
              let raw = defaults.string(forKey: kinetyIssuesKey),
              let data = raw.data(using: .utf8),
              let decoded = try? JSONDecoder().decode([WidgetIssueItem].self, from: data) else {
            return []
        }
        return decoded
    }
}

struct MyIssuesWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: KinetyIssuesEntry

    private var maxRows: Int {
        switch family {
        case .systemSmall: return 3
        case .systemMedium: return 4
        default: return 8
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .center) {
                Text("Mis issues")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(.primary)
                Spacer()
                if !entry.issues.isEmpty {
                    Text(entry.issues.count >= 12 ? "12+ activas" : "\(entry.issues.count) activas")
                        .font(.system(size: 11, weight: .medium))
                        .foregroundStyle(.secondary)
                }
            }

            if entry.issues.isEmpty {
                Spacer()
                VStack(spacing: 4) {
                    Text("Sin issues activas")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(.primary)
                    Text("Toca para abrir Kinety")
                        .font(.system(size: 11))
                        .foregroundStyle(.secondary)
                }
                .frame(maxWidth: .infinity)
                Spacer()
            } else {
                VStack(alignment: .leading, spacing: 6) {
                    ForEach(entry.issues.prefix(maxRows)) { issue in
                        if let url = URL(string: "kinety://app/issue/\(issue.id)") {
                            Link(destination: url) {
                                issueRow(issue)
                            }
                        } else {
                            issueRow(issue)
                        }
                    }
                }
                Spacer(minLength: 0)
            }
        }
        .padding(12)
        .widgetBackground()
    }

    @ViewBuilder
    private func issueRow(_ issue: WidgetIssueItem) -> some View {
        HStack(spacing: 6) {
            Circle()
                .fill(statusColor(issue.statusRaw))
                .frame(width: 7, height: 7)
            Text(issue.code)
                .font(.system(size: 11, weight: .semibold, design: .monospaced))
                .foregroundStyle(.secondary)
                .lineLimit(1)
            Text(issue.title)
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(.primary)
                .lineLimit(1)
            Spacer(minLength: 0)
        }
    }

    private func statusColor(_ raw: String?) -> Color {
        switch raw?.lowercased() {
        case "in_progress": return Color(red: 0.96, green: 0.62, blue: 0.04)
        case "done": return Color(red: 0.06, green: 0.72, blue: 0.50)
        case "todo": return Color(red: 0.64, green: 0.24, blue: 0.35)
        default: return Color.secondary
        }
    }
}

private extension View {
    @ViewBuilder
    func widgetBackground() -> some View {
        if #available(iOSApplicationExtension 17.0, *) {
            self.containerBackground(for: .widget) {
                Color(.secondarySystemBackground)
            }
        } else {
            self.background(Color(.secondarySystemBackground))
        }
    }
}

@main
struct MyIssuesWidget: Widget {
    let kind: String = "MyIssuesWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: KinetyIssuesProvider()) { entry in
            MyIssuesWidgetView(entry: entry)
        }
        .configurationDisplayName("Mis issues")
        .description("Tus issues activas de Kinety con acceso directo.")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge])
    }
}
