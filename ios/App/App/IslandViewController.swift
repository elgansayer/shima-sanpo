import Capacitor
import UIKit
import WebKit

final class IslandViewController: CAPBridgeViewController {
    private var exportDelegate: IslandExportDelegate?

    override func capacitorDidLoad() {
        super.capacitorDidLoad()
        guard let webView, let navigationDelegate = webView.navigationDelegate else { return }
        let exportDelegate = IslandExportDelegate(navigationDelegate: navigationDelegate, presenter: self)
        self.exportDelegate = exportDelegate
        webView.navigationDelegate = exportDelegate
    }
}

// Capacitor continues handling normal navigation, external links, and bridge lifecycle.
private final class IslandExportDelegate: NSObject, WKNavigationDelegate, WKDownloadDelegate {
    private let navigationDelegate: WKNavigationDelegate
    private weak var presenter: UIViewController?
    private var destinations: [WKDownload: URL] = [:]

    init(navigationDelegate: WKNavigationDelegate, presenter: UIViewController) {
        self.navigationDelegate = navigationDelegate
        self.presenter = presenter
    }

    override func responds(to selector: Selector!) -> Bool {
        super.responds(to: selector) || navigationDelegate.responds(to: selector)
    }

    override func forwardingTarget(for selector: Selector!) -> Any? {
        navigationDelegate.responds(to: selector) ? navigationDelegate : super.forwardingTarget(for: selector)
    }

    func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction,
                 decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
        let origin = action.sourceFrame.securityOrigin
        if action.shouldPerformDownload, action.request.url?.scheme == "blob",
           origin.protocol == "capacitor", origin.host == "localhost" {
            decisionHandler(.download)
        } else if navigationDelegate.webView?(webView, decidePolicyFor: action, decisionHandler: decisionHandler) == nil {
            decisionHandler(.cancel)
        }
    }

    func webView(_ webView: WKWebView, navigationAction: WKNavigationAction, didBecome download: WKDownload) {
        download.delegate = self
    }

    func download(_ download: WKDownload, decideDestinationUsing response: URLResponse, suggestedFilename: String,
                  completionHandler: @escaping (URL?) -> Void) {
        do {
            let files = FileManager.default
            let documents = try files.url(for: .documentDirectory, in: .userDomainMask, appropriateFor: nil, create: true)
            let exports = documents.appendingPathComponent("Exports", isDirectory: true)
            try files.createDirectory(at: exports, withIntermediateDirectories: true)

            let filename = (suggestedFilename as NSString).lastPathComponent
            guard !filename.isEmpty, filename != ".", filename != ".." else {
                completionHandler(nil)
                return
            }
            var destination = exports.appendingPathComponent(filename)
            if files.fileExists(atPath: destination.path) || destinations.values.contains(destination) {
                destination = exports.appendingPathComponent("\(UUID().uuidString)-\(filename)")
            }
            destinations[download] = destination
            completionHandler(destination)
        } catch {
            completionHandler(nil)
            showSaveError()
        }
    }

    func downloadDidFinish(_ download: WKDownload) {
        guard let url = destinations.removeValue(forKey: download),
              let presenter, presenter.presentedViewController == nil else { return }
        let share = UIActivityViewController(activityItems: [url], applicationActivities: nil)
        share.popoverPresentationController?.sourceView = presenter.view
        share.popoverPresentationController?.sourceRect = CGRect(x: presenter.view.bounds.midX,
                                                                  y: presenter.view.bounds.midY, width: 1, height: 1)
        presenter.present(share, animated: true)
    }

    func download(_ download: WKDownload, didFailWithError error: Error, resumeData: Data?) {
        if let url = destinations.removeValue(forKey: download) {
            try? FileManager.default.removeItem(at: url)
        }
        showSaveError()
    }

    private func showSaveError() {
        guard let presenter, presenter.presentedViewController == nil else { return }
        let alert = UIAlertController(title: "Could not save export", message: "Please try the export again.", preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "OK", style: .default))
        presenter.present(alert, animated: true)
    }
}
