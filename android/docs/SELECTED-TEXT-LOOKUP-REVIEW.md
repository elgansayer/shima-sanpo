# Selected-text lookup translation review

This tracks [issue #89](https://github.com/elgansayer/shima-sanpo/issues/89), the follow-up to
[issue #86](https://github.com/elgansayer/shima-sanpo/issues/86). All 24 locales need fluent-speaker
sign-off. Add the reviewer's name or handle, app revision, device and Android version, and an
evidence link when a review lands. Record each correction with its resource key and proposed wording.

**Sign-off status:** 0 of 24 locales signed off. Every locale still needs review by a fluent
speaker; none has a reviewer assigned yet.

## Locale tracker

Each qualifier identifies its `android/app/src/main/res/<qualifier>/selected_text_lookup.xml`.
“Full review” means all 11 strings and the device checks below are outstanding. The questions in
the table are starting points for reviewers.

| Qualifier | Locale | Fluent reviewer | Outstanding corrections and checks |
| --- | --- | --- | --- |
| `values-ar` | Arabic | Unassigned | Full review. Check offline dictionary terminology and bidirectional layout around `Shima Sanpo`, `JMdict / EDRDG` and the Japanese dictionary form. |
| `values-bn` | Bengali | Unassigned | Full review. Check the spacing and naturalness of `অভিধান রূপ` and the brand suffix in the menu label. |
| `values-cy` | Welsh | Unassigned | Full review. In `selected_text_lookup_empty`, check whether `amdani` can refer to both `air` and `frawddeg`. |
| `values-de` | German | Unassigned | Full review. Check whether the passive loading text feels natural and the menu label fits at large text sizes. |
| `values-el` | Greek | Unassigned | Full review. Check `Λεξικογραφικός τύπος` as a learner-facing term and the wording for the offline dictionary. |
| `values-es` | Spanish | Unassigned | Full review. Check `Consulta de japonés` and whether `frase` suits a sentence lookup. |
| `values-fr` | French | Unassigned | Full review. Check `Forme du dictionnaire` as the label for the base form of a conjugated word. |
| `values-hi` | Hindi | Unassigned | Full review. Check whether `Shima Sanpo में देखें` is specific enough in the caller's menu. |
| `values-in` | Indonesian | Unassigned | Full review. Check whether `Pencarian bahasa Jepang` clearly means looking up Japanese text and whether `Bentuk kamus` is familiar to learners. |
| `values-it` | Italian | Unassigned | Full review. Check whether `Ricerca in giapponese` suggests the search UI is Japanese and whether `Forma da dizionario` is the usual learner term. |
| `values-ja` | Japanese | Unassigned | Full review. Confirm `辞書形` in a conjugated example and check how English definitions are read aloud. |
| `values-ko` | Korean | Unassigned | Full review. Check whether `일본어를 검색하는 중…` clearly refers to looking up the selection. |
| `values-nl` | Dutch | Unassigned | Full review. Check whether `Zoekvenster sluiten` describes the Close button in the full-screen activity. |
| `values-pl` | Polish | Unassigned | Full review. Check `sprawdź` and `wyszukiwanie` for a consistent lookup action. |
| `values-pt` | Portuguese | Unassigned | Full review. Record the tested region and check the shared strings for Brazilian and European Portuguese. |
| `values-ru` | Russian | Unassigned | Full review. Check whether the change in register between `Ищем` and the other status messages works in context. |
| `values-sv` | Swedish | Unassigned | Full review. Check `ordlista` versus `ordbok` for a dictionary that gives definitions and `Grundform` for the dictionary form. |
| `values-sw` | Swahili | Unassigned | Full review. In `selected_text_lookup_empty`, check noun-class agreement of `kuitafuta` with `neno` and `sentensi`. |
| `values-th` | Thai | Unassigned | Full review. Check natural line breaks at large text size and whether `ค้นคำภาษาญี่ปุ่น` covers sentences. |
| `values-tr` | Turkish | Unassigned | Full review. Check `Sözlük biçimi` as a learner-facing term and the phrasing of the credit line. |
| `values-uk` | Ukrainian | Unassigned | Full review. Check `Словникова форма` and consistency of the error and search messages. |
| `values-ur` | Urdu | Unassigned | Full review. Check whether `لغوی صورت` is suitable for learners and inspect mixed Latin, Urdu and Japanese text in RTL. |
| `values-vi` | Vietnamese | Unassigned | Full review. Check `Tra cứu tiếng Nhật` and `Dạng từ điển` in the sentence view. |
| `values-zh` | Chinese | Unassigned | Full review. Check `词典形` as a learner-facing label and verify the TalkBack language of the Chinese title, section heading and dictionary-form label. |

## Device checklist

Use a disposable test device or emulator. Set the system language and region for the locale and
leave the app language on System default. The app's declared per-app locale list currently exposes
only `en-GB`. The caller owns the selection menu, so check its label in a real caller even if the
lookup activity was already tested directly.

1. In another app with selectable text, open the selection menu on `猫` and check that the label
   names Shima Sanpo and makes the action clear. Open it and check the title, loading state, reading
   `ねこ`, English dictionary meanings, source credit, and Close button's accessible name.
2. Look up `駅へ行く。` and an inflected sentence such as `昨日りんごを食べました。`. Check the Japanese
   preview and word order, the section heading and the dictionary form, such as `食べる`. The label
   contains `%1$s` in every locale. Check the displayed word appears once and its characters are intact.
3. Exercise missing, blank and non-Japanese input. A direct `android.intent.action.PROCESS_TEXT`
   intent without `android.intent.extra.PROCESS_TEXT` can reach the empty state. Try `猫` repeated
   240 and 241 times to check the length boundary. For no results, try `ゟ` and confirm the fixture
   has no match with the tested dictionary. Use a dedicated debug build with a failing dictionary
   load to check the unavailable message. Normal lookup should work in airplane mode. Check that
   the messages distinguish these cases and tell the reader what they can do.
4. At 200% system font scale on a narrow phone, check the title and Close button, scrolling to the
   final card and credit, and line wrapping on the error screens. Repeat in Arabic and Urdu. Check
   RTL alignment and the reading order of mixed-script text and punctuation.
5. Enable TalkBack and install the relevant voices. In a locale other than English or Japanese,
   listen for the UI language, Japanese readings and English meanings in the same flow. Check
   loading and error announcements and focus order through results and Close. With Chinese as the
   system language, verify that TalkBack reads the localized copy in Chinese.
6. Open the action from both selectable read-only text and an editable field. Use Android Back and
   repeat with Close. Check that the original caller returns and that its text is unchanged, including
   any Japanese compatibility forms. Check the caller text independently of the lookup preview.

## Source inspection

- XML parsing confirmed 24 files, 264 nonempty strings, the same 11 keys as the English fallback, and
  matching format placeholders. The only placeholder is `%1$s` in the dictionary-form label.
- The activity trims and applies NFKC to the selected text before lookup and presentation. For
  example, a selection of ` 「ﾈｺ」 ` becomes `「ネコ」` in the preview. Review whether to retain the
  verbatim preview while normalizing the query. The activity calls `finish()` without setting a
  replacement result. The existing instrumented test checks Close for a cancelled result with no
  data. The external selection menu and Android Back still need a caller test.
- `Heading` and the formatted dictionary-form label use `tagged`, which applies `ja-JP` to Han
  characters. The Chinese headings and `词典形` therefore receive Japanese language tagging along
  with the Japanese results. English definitions also lack an explicit English tag. Review the actual
  voices on a device before marking TalkBack language switching complete.

## Recorded checks

- 2027-01-01: XML audit of the 24 `values-*/selected_text_lookup.xml` files found 264 nonempty
  strings, the same 11 keys as the English fallback in `values/strings.xml`, and matching `%1$s`
  placeholders. The Japanese source strings are unchanged by this review task.
- 2027-01-01: `./gradlew testDebugUnitTest lintDebug` on JDK 21 with Android SDK 37.2 passed. Local
  unit tests: 79 run, 0 failed. Lint reported 24 `UnusedTranslation` warnings (one per locale,
  because the locale is present but not declared in `xml/locales_config`) plus 12 unrelated
  warnings/notes, with no string-format or missing-translation errors.
- 2027-01-01: `.factory/verify.sh` passed (`FACTORY VERIFY PASS`).
- Android device jobs in CI still fail in `KeyboardTest`, `StudyHomeTest`, and `WalkUiTest`; the
  same failures occur on `main`, and this review change touches documentation only. Device sign-off
  for the selected-text lookup therefore remains outstanding for all locales.
