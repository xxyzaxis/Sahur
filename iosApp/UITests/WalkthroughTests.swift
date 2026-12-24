// iosApp/UITests/WalkthroughTests.swift
//
// Walks the app in the simulator as a person would, no account signed in: what launching it and looking
// (tools/ios/simulator-check.sh) cannot tell. Every step leaves a screenshot and what the system's
// accessibility tree held, in the folder CHECK_DIR names, since a failure here is read from CI.

import XCTest

final class WalkthroughTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() {
        continueAfterFailure = true
        addUIInterruptionMonitor(withDescription: "System Dialogs") { alert in
            if alert.buttons["Allow While Using App"].exists {
                alert.buttons["Allow While Using App"].tap()
                return true
            }
            if alert.buttons["OK"].exists {
                alert.buttons["OK"].tap()
                return true
            }
            if alert.buttons["Allow"].exists {
                alert.buttons["Allow"].tap()
                return true
            }
            return false
        }
    }

	func testWalkthrough() {

		app.launch()
		step("home", shows: "Connect Spotify", timeout: 60)

		guard tap("Library") else { return }
		guard tap("Walkthrough Ñandú") else { return }
		step("playing", shows: "Pause", timeout: 25)

		app.coordinate(withNormalizedOffset: CGVector(dx: 0.35, dy: 0.86)).tap()
		sleep(3)
		record("player")

		let From = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.3))
		From.press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.85)), withVelocity: .fast, thenHoldForDuration: 0)
		sleep(2)
		step("player-closed", shows: "Library", timeout: 5)

		guard tap("Search") else { return }
		sleep(3)
		record("search")

		XCUIDevice.shared.press(.home)
		let Home = XCUIApplication(bundleIdentifier: "com.apple.springboard")
		sleep(2)
		Home.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.62)).press(forDuration: 2.5)
		sleep(2)

		for Name in ["Edit", "Add Widget"] where Home.buttons[Name].waitForExistence(timeout: 5) {
			Home.buttons[Name].firstMatch.tap()
			sleep(2)
		}

		let Field = Home.searchFields.firstMatch
		guard Field.waitForExistence(timeout: 8) else { return record("widget-unreachable") }
		Field.tap()
		Field.typeText("Сахур")
		sleep(3)
		record("widget-search")
		Home.collectionViews.cells.matching(NSPredicate(format: "label CONTAINS %@", "Сахур")).firstMatch.tap()
		sleep(3)
		Home.swipeLeft()
		sleep(2)
		record("widget-gallery")

		let Add = Home.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Add Widget")).firstMatch
		guard Add.exists else { return }
		Add.tap()
		sleep(3)
		XCUIDevice.shared.press(.home)
		sleep(3)
		record("widget")

	}

    /// The text field labelled exactly [label], further down a screen of many.
    private func fill(_ label: String, _ text: String) -> Bool {
        let field = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@ OR label BEGINSWITH %@", label, label + " ")).firstMatch
        guard scrollTo(field) else { return false }
        // A tap the simulator drops leaves no keyboard, and typing then fails the whole run (seen in
        // CI on "Server address"): tap again until the keyboard is up.
        field.tap()
        for _ in 0..<2 where !app.keyboards.firstMatch.waitForExistence(timeout: 3) {
            field.tap()
        }
        guard app.keyboards.count > 0 else {
            XCTFail("no keyboard for \(label)")
            record("no-keyboard-\(label)")
            return false
        }
        app.typeText(text + "\n")
        sleep(1)
        record("filled-\(label)")
        return true
    }

    private func scrollTo(_ target: XCUIElement) -> Bool {
        _ = target.waitForExistence(timeout: 5)
        // A drag held at its end, not swipeUp(): that one moved the audio settings some 180 points, and the
        // own server's field was some 42 of them down (CI, 2026-12-22: 40 were not enough). From above where
        // the keyboard starts, and down the middle: 12 points from the edge, 40 drags moved nothing.
        let from = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.58))
        let to = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.15))
        for _ in 0..<60 where !(target.exists && target.isHittable) {
            from.press(forDuration: 0.05, thenDragTo: to, withVelocity: .fast, thenHoldForDuration: 0.1)
        }
        guard target.exists && target.isHittable else {
            XCTFail("could not reach \(target)")
            record("unreachable")
            return false
        }
        return true
    }

    private func element(_ text: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS[c] %@", text)).firstMatch
    }

    private func tap(_ text: String) -> Bool {
        let target = element(text)
        guard target.waitForExistence(timeout: 20) else {
            XCTFail("nothing reads \"\(text)\"")
            record("missing-\(text)")
            return false
        }
        target.tap()
        return true
    }

    private func step(_ name: String, shows text: String, timeout: TimeInterval = 20) {
        let found = element(text).waitForExistence(timeout: timeout)
        record(name)
        XCTAssertTrue(found, "\(name): nothing reads \"\(text)\"")
    }

    /// For what the matching cannot tell by presence: "Play" is in "Playlists", "Logs" in "View logs".
    private func gone(_ name: String, _ text: String, timeout: TimeInterval = 10) {
        let left = expectation(for: NSPredicate(format: "exists == false"), evaluatedWith: element(text))
        let result = XCTWaiter.wait(for: [left], timeout: timeout)
        record(name)
        XCTAssertEqual(result, .completed, "\(name): \"\(text)\" is still there")
    }

    private var count = 0

    private func record(_ name: String) {
        count += 1
        let screenshot = XCUIScreen.main.screenshot()
        let attachment = XCTAttachment(screenshot: screenshot)
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
        guard let dir = ProcessInfo.processInfo.environment["CHECK_DIR"] else { return }
        let base = URL(fileURLWithPath: dir).appendingPathComponent(String(format: "walk-%02d-%@", count, name))
        try? screenshot.pngRepresentation.write(to: base.appendingPathExtension("png"))
        try? app.debugDescription.write(to: base.appendingPathExtension("txt"), atomically: true, encoding: .utf8)
    }
}
