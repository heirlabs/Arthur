import HeirMacCore
import AppKit
import SwiftUI

@MainActor
final class HeirMacAppDelegate: NSObject, NSApplicationDelegate {
    weak var controller: HeirMacController?

    func applicationDidFinishLaunching(_ notification: Notification) {
        NSApp.setActivationPolicy(.regular)
        controller?.bootstrapIfNeeded()
    }

    func applicationWillTerminate(_ notification: Notification) {
        controller?.shutdownForTermination()
    }

    func applicationShouldTerminateAfterLastWindowClosed(_ sender: NSApplication) -> Bool {
        // Keep running in MenuBarExtra + global ⌥Space hotkey when main window is closed.
        false
    }
}

@main
struct HeirMacApp: App {
    @NSApplicationDelegateAdaptor(HeirMacAppDelegate.self) private var appDelegate
    @StateObject private var controller = HeirMacController()

    var body: some Scene {
        WindowGroup("Heir", id: "main") {
            HeirMainWindowView(controller: controller)
                .frame(minWidth: 900, minHeight: 620)
                .onAppear {
                    appDelegate.controller = controller
                    controller.bootstrapIfNeeded()
                }
        }
        .windowToolbarStyle(.unifiedCompact(showsTitle: false))
        .commands {
            CommandGroup(after: .appVisibility) {
                Button("Ask Arthur Pill") {
                    controller.toggleFloatingPill()
                }
                .keyboardShortcut(" ", modifiers: [.option])

                Button("Pair HeirOS iOS…") {
                    controller.refreshPairingInfo()
                    controller.showPairingSheet = true
                }
                .keyboardShortcut("p", modifiers: [.command, .shift])
            }
        }

        MenuBarExtra("Heir", systemImage: "sparkles") {
            HeirMenuBarContent(controller: controller)
        }
    }
}

private struct HeirMainWindowView: View {
    @ObservedObject var controller: HeirMacController

    var body: some View {
        Group {
            if let distRoot = controller.distRoot {
                HeirMacWebView(controller: controller, distRoot: distRoot)
            } else {
                ContentUnavailableView {
                    Label("Heir Web UI Not Found", systemImage: "exclamationmark.triangle")
                } description: {
                    Text("Build heir/apps/app/dist/ with `pnpm --filter @repo/app build` or launch HeirMac.app built by build-app.sh.")
                } actions: {
                    Button("Retry") {
                        controller.bootstrapIfNeeded()
                    }
                    .buttonStyle(.borderedProminent)
                }
            }
        }
        .toolbar {
            ToolbarItemGroup(placement: .navigation) {
                Button {
                    controller.showLogsPopover.toggle()
                } label: {
                    HStack(spacing: 6) {
                        Circle()
                            .fill(daemonStatusColor)
                            .frame(width: 8, height: 8)
                        Text("Agent: \(controller.daemon.state.label)")
                            .font(.caption.weight(.medium))
                    }
                    .padding(.horizontal, 6)
                }
                .popover(isPresented: $controller.showLogsPopover) {
                    DaemonLogsPopoverView(daemon: controller.daemon)
                }
                .help("Agent daemon status & live logs")
            }

            ToolbarItemGroup(placement: .primaryAction) {
                Button {
                    controller.permissions.refresh()
                    controller.showPermissionsPopover.toggle()
                } label: {
                    Label(
                        controller.permissions.summaryLabel,
                        systemImage: controller.permissions.allGranted ? "checkmark.shield.fill" : "exclamationmark.shield.fill"
                    )
                    .foregroundStyle(controller.permissions.allGranted ? .green : .orange)
                }
                .popover(isPresented: $controller.showPermissionsPopover) {
                    PermissionsPopoverView(permissions: controller.permissions)
                }
                .help("macOS Accessibility & Screen Recording permissions")

                Button {
                    controller.refreshPairingInfo()
                    controller.showPairingSheet = true
                } label: {
                    Label("Pair Phone", systemImage: "qrcode")
                }
                .help("Show HeirOS iOS QR pairing sheet (:\(controller.proxyPort))")

                Button {
                    controller.toggleFloatingPill()
                } label: {
                    Label("Ask Pill", systemImage: controller.isPillVisible ? "sparkles.rectangle.stack.fill" : "sparkles.rectangle.stack")
                }
                .help("Toggle Floating Ask Arthur Pill (⌥Space)")
            }
        }
        .sheet(isPresented: $controller.showPairingSheet) {
            PairingSheetView(controller: controller)
        }
    }

    private var daemonStatusColor: Color {
        switch controller.daemon.state {
        case .running: return .green
        case .starting: return .yellow
        case .stopped: return .gray
        case .failed: return .red
        }
    }
}

private struct HeirMenuBarContent: View {
    @ObservedObject var controller: HeirMacController
    @Environment(\.openWindow) private var openWindow

    var body: some View {
        Text("Agent: \(controller.daemon.state.label) (:\(controller.daemon.configuration.port))")
        Text("Pairing Proxy: \(controller.proxyRunning ? ":\(controller.proxyPort)" : "Offline") • \(controller.detectedAddress.kind.displayLabel)")
        Text("Permissions: \(controller.permissions.summaryLabel)")

        Divider()

        Button("Open Heir Window") {
            openWindow(id: "main")
            controller.activateMainWindow()
        }

        Button("Toggle Ask Arthur Pill (⌥Space)") {
            controller.toggleFloatingPill()
        }

        Button("Pair HeirOS iOS (QR)…") {
            openWindow(id: "main")
            controller.activateMainWindow()
            controller.refreshPairingInfo()
            controller.showPairingSheet = true
        }

        Divider()

        Button("Restart Agent Daemon") {
            controller.restartDaemon()
        }

        Button("Open Accessibility Settings…") {
            controller.permissions.openAccessibilitySettings()
        }

        Button("Open Screen Recording Settings…") {
            controller.permissions.openScreenRecordingSettings()
        }

        Divider()

        Button("Quit HeirMac") {
            NSApp.terminate(nil)
        }
        .keyboardShortcut("q")
    }
}
