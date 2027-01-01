"""Run against a local server for web/dist with Python Playwright and Chromium."""
import json
from pathlib import Path
from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parents[2]
SITE = "http://127.0.0.1:17644/"
HOST = "https://elgansayer.github.io/shima-courses/"


def test(page):
    errors, requests = [], []
    page.on("pageerror", lambda e: errors.append(str(e)))
    page.on("dialog", lambda dialog: dialog.accept())
    page.on("request", lambda request: requests.append(request.url) if request.url.startswith(HOST) else None)
    page.add_init_script("""
        window.Audio = class extends Audio {
          constructor(...args) {super(...args);window.track=this;window.clips=(window.clips||0)+1;}
        };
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
    page.evaluate("for(const lang of ['es','fr']) localStorage.setItem('islands:voice:'+lang,lang)")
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
    page.evaluate("for(const lang of ['es','fr']) localStorage.removeItem('islands:voice:'+lang)")
    page.context.set_offline(True)
    page.reload()
    click("Saludos · es")
    click("Listen")
    page.wait_for_function("track.currentTime>0 && !track.paused")
    click("Pause")
    assert page.evaluate("track.paused")
    page.locator("article select").first.select_option("1.5")
    page.locator("article select").nth(1).select_option("7")
    page.wait_for_function("track.currentTime>=0.50 && track.paused && track.playbackRate===1.5")
    assert page.locator('.study[data-key="text"][data-start="7"]').evaluate("e=>!!e.style.background")
    click("Resume")
    page.wait_for_function("clips===6 && track.ended")
    assert not page.evaluate("window.utterance")
    click("Close")
    pair("fi", "ar")
    click("Create")
    page.locator("article input").fill("Island")
    page.locator("textarea").fill("Kiitos!|شكرًا!")
    click("Save")
    click("Island · fi")
    click("Review")
    click("Reveal")
    click("Remembered")
    page.get_by_text("Reveal", exact=True).wait_for()
    with page.expect_download() as download:
        click("Export")
    click("Close")
    with page.expect_file_chooser() as chooser:
        click("Import")
    chooser.value.set_files(download.value.path())
    page.get_by_text("Island · fi", exact=True).wait_for()
    assert page.get_by_text("Island · fi", exact=True).count() == 1
    with page.expect_download() as backup:
        click("Library backup")
    archive = json.loads(backup.value.path().read_bytes())
    assert len(archive["packs"]) == 1 and archive["packs"][0]["language"] == "fi"
    assert next(iter(archive["reviews"].values()))["correct"] == 1
    page.evaluate("""void (IDBObjectStore.prototype.put = function() {
        throw new DOMException('Full','QuotaExceededError')
    })""")
    with page.expect_file_chooser() as chooser:
        click("Import")
    chooser.value.set_files(ROOT / "spec/courses/hola.json")
    page.get_by_text("QuotaExceededError", exact=False).wait_for()
    page.reload()
    page.get_by_text("Island · fi", exact=True).wait_for()
    assert page.get_by_text("Island · fi", exact=True).count() == 1
    page.evaluate("""() => new Promise((resolve,reject)=>{
        const req=indexedDB.deleteDatabase('shima-library');
        req.onsuccess=resolve;
        req.onerror=reject;
    })""")
    page.reload()
    with page.expect_file_chooser() as chooser:
        click("Import")
    chooser.value.set_files(backup.value.path())
    click("Island · fi")
    click("Close")
    with page.expect_download() as restored:
        click("Library backup")
    assert json.loads(restored.value.path().read_bytes()) == archive
    pair("ja", "en")
    fixture = ROOT / "spec/island-pack/examples/renshuu-islands.json"
    with page.expect_file_chooser() as chooser:
        click("Import")
    chooser.value.set_files(fixture)
    click("My morning train · ja")
    for word in ["電車", "でんしゃ", "densha"]:
        click(word)
        page.locator("dialog").get_by_text("train",exact=True).wait_for()
        page.locator("dialog button").last.click()
    click("Text options")
    page.get_by_label("Above the text").check()
    assert page.locator("ruby rt").first.inner_text()=="でんしゃ"
    with page.expect_download() as exported:
        click("Export")
    assert json.loads(exported.value.path().read_bytes())==json.loads(fixture.read_bytes())
    click("Close")
    page.context.set_offline(False)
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
