"""Run against a local server for web/dist with Python Playwright and Chromium."""
from pathlib import Path
from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parents[2]
SITE = "http://127.0.0.1:17644/"
HOST = "https://openclaw.tail4ca764.ts.net:10000/"


def test(page):
    errors, requests = [], []
    page.on("pageerror", lambda e: errors.append(str(e)))
    page.on("dialog", lambda dialog: dialog.accept())
    page.on("request", lambda request: requests.append(request.url) if request.url.startswith(HOST) else None)
    page.add_init_script("""
        window.SpeechSynthesisUtterance = class { constructor(text) { this.text=text; } };
        Object.defineProperty(window,'speechSynthesis',{value:{
          getVoices:()=>['es','fr'].map(lang=>({lang,name:lang,voiceURI:lang,localService:true})),
          speak:u=>window.utterance=u, cancel:()=>window.utterance=null,
          pause(){this.paused=true}, resume(){this.paused=false}
        }});
    """)
    page.goto(SITE)
    page.evaluate("navigator.serviceWorker.ready")
    assert not requests

    def click(label):
        page.get_by_text(label, exact=True).first.click()

    def pair(learn, meaning):
        for i, value in enumerate([learn, meaning]):
            page.locator("input").nth(i).fill(value)
            page.keyboard.press("Tab")

    pair("es", "fr")
    click("Find courses")
    page.get_by_text("Saludos · es → fr").wait_for()
    assert requests == [HOST + "catalog.json"]
    page.locator("article:visible button").first.click()
    click("Saludos · es")
    assert len(requests) == 2 and requests[1].startswith(HOST + "saludos-")
    click("Listen")
    assert page.evaluate("utterance.lang") == "es"
    page.evaluate("utterance.onboundary({name:'word',charIndex:1})")
    assert page.get_by_role("button",name="Hola",exact=True).evaluate("e=>!!e.style.background")
    click("Pause")
    assert page.evaluate("speechSynthesis.paused")
    click("Resume")
    page.evaluate("utterance.onend()")
    assert page.evaluate("utterance.lang") == "fr"
    page.locator("header select").select_option("fr")
    assert page.evaluate("utterance.lang") == "fr"
    click("Bonjour")
    page.locator("dialog button").first.click()
    assert page.evaluate("[utterance.lang,utterance.text]") == ["fr", "Bonjour"]
    page.locator("dialog button").last.click()
    click("Réviser")
    assert not page.get_by_role("button",name="Hola",exact=True).count()
    click("Afficher")
    page.get_by_role("button",name="Hola",exact=True).wait_for()
    page.locator("header select").select_option("en")
    page.context.set_offline(True)
    page.reload()
    click("Saludos · es")
    click("Close")
    pair("fi", "ar")
    click("Create")
    page.locator("article input").fill("Island")
    page.locator("textarea").fill("Kiitos!|شكرًا!")
    click("Save")
    click("Island · fi")
    with page.expect_download() as download:
        click("Export")
    click("Close")
    with page.expect_file_chooser() as chooser:
        click("Import")
    chooser.value.set_files(download.value.path())
    page.get_by_text("Island · fi").nth(1).wait_for()
    page.evaluate("""void (IDBObjectStore.prototype.put = function() {
        throw new DOMException('Full','QuotaExceededError')
    })""")
    with page.expect_file_chooser() as chooser:
        click("Import")
    chooser.value.set_files(ROOT / "spec/courses/hola.json")
    page.get_by_text("QuotaExceededError", exact=False).wait_for()
    page.reload()
    page.get_by_text("Island · fi").nth(1).wait_for()
    page.context.set_offline(False)
    pair("ja", "en")
    click("Find courses")
    page.get_by_text("日本語 · ja → en").wait_for()
    page.locator("article:visible button").last.click()
    page.get_by_text("Japanese · JLPT and kanji").wait_for(timeout=90000)
    click("Japanese · JLPT and kanji")
    page.get_by_text("Island map", exact=True).first.wait_for(state="attached")
    assert not errors, errors


if __name__ == "__main__":
    with sync_playwright() as driver:
        browser = driver.chromium.launch()
        test(browser.new_page(viewport={"width": 390, "height": 844}))
        browser.close()
        print("Library browser test passed")
