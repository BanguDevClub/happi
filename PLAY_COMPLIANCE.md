# Google Play Compliance Review

**Reviewed:** 2026-12-05  
**App:** Happi (`com.cassiofernando.happi`)  
**Version under review:** 0.0.4 (`versionCode` 4)  
**Target SDK:** 37 (minor 2 compile SDK), min SDK 26

This document records a code-level review against Google Play's current developer policies
and the Google Play Developer Distribution Agreement. It is not legal advice; Play Console
declarations and Google's review remain authoritative.

## Official sources reviewed

- [Developer Program Policy](https://support.google.com/googleplay/android-developer/answer/18265346?hl=en) (effective October 29, 2026)
- [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en)
- [Prepare your app for review (App content)](https://support.google.com/googleplay/android-developer/answer/9859455?hl=en)
- [Data safety section](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)
- [Target API level requirements](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en)
- [Content rating requirements](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en)
- [Google Play Developer Distribution Agreement](https://play.google/intl/en_us/developer-distribution-agreement.html) (effective September 15, 2025)

## Code-level findings

| Area | Finding | Status |
| --- | --- | --- |
| Network and data transmission | No `INTERNET` permission. All birthday data is stored in the app's private DataStore. Exports use Android's Storage Access Framework and are initiated by the user. | Pass |
| Runtime permissions | No runtime permissions are declared. The only APK permission is the auto-generated signature-level `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` used internally by AndroidX. No sensitive-permission declaration form is needed. | Pass |
| Privacy policy | `PRIVACY.md` and an in-app Privacy policy screen were added. Every Play app must provide a privacy policy, even when it does not access personal data. | App pass; hosting pending |
| Data safety declarations | On-device processing is outside Play's definition of "collection"; user-initiated export/import is outside its definition of "sharing". With no other SDKs, the form should declare no data collected or shared. The form must still be completed. | Declaration pending |
| Accounts | The app has no accounts, login, or server-side data. Account-deletion requirements do not apply. | Pass / N/A |
| Ads and monetization | No advertising SDKs, paid content, subscriptions, or billing. The store listing must declare **No ads**. | Pass; declaration pending |
| Target API | New apps and updates must target Android 16 (API 36) or higher starting August 31, 2026. Happi targets API 37. | Pass |
| Minimum functionality | A complete offline birthday manager with list, calendar, tags, and text backup. | Pass |
| Deceptive behavior / impersonation | Brand references to other products were removed. The icon, name, and screenshots remain original and must not imply affiliation. | Pass after store-listing review |
| Intellectual property | App code is MIT-licensed. Bundled fonts are OFL-licensed with their license texts included. Material Icons are used through the AndroidX library under its license. No third-party brand assets are included. Trademark availability of the "Happi" name was not assessed. | Residual risk |
| Content rating | No violence, sexual content, gambling, profanity, drugs, or user-generated content sharing. The IARC questionnaire must be completed in Play Console. | Questionnaire pending |
| Target audience | The app is not directed to children and its policy says so. The Play Console target-audience selection must match. If any under-13 group is selected, the Play Families policy applies. | Decision pending |
| Families policy | Not applicable if the app is declared not directed to children. | Depends on audience |
| App access | All functionality is available without credentials; no reviewer login is required. | Pass |
| In-app purchases / payments | None. | Pass |
| Restricted content / sensitive verticals | No health, financial, government, gambling, news, or political content. | Pass |
| UGC | Names and tags are private on-device content and are not shared or discoverable. Public UGC policy is not applicable. | Pass |
| Security | App-private storage, no network permission, Android backup disabled. No credential handling. | Pass |
| DDA / developer account | A verified Play developer account and acceptance of the DDA are required before distribution. | Account action |

## Required Play Console actions before submission

1. **Host the privacy policy publicly.** Put `PRIVACY.md` on an active, public HTTPS page
   with no login, geofencing, or PDF. A GitHub Pages page is suitable. Add that URL in
   Play Console and keep the in-app Privacy policy screen and `PRIVACY.md` consistent.
   The privacy contact link (`github.com/BanguDevClub/happi/issues`) must also be publicly
   reachable; if the repository is private, replace it with a public contact channel in both
   the policy and the in-app policy screen.
2. **Complete Data safety.** Declare that no user data is collected or shared. On-device
   access and the user-initiated `.txt` export/import do not meet Play's definitions of
   collection or sharing. Complete the form even though no data is collected, and link the
   privacy policy.
3. **Complete the App content declarations:** ads (**No**), content rating questionnaire,
   target audience and content, app access (no restrictions), and any applicable
   government/financial/health/news declarations (none).
4. **Choose the target audience.** The app is not designed for children; select the
   corresponding audience. Adding children would trigger the Families policy and additional
   requirements.
5. **Build and sign with the production upload key.** Run `./scripts/configure.sh` to
   generate the local `.env`/keystore, then use the signed AAB (`bundleRelease`) and Play App
   Signing. Debug or locally signed APKs are not distribution artifacts.
6. **Prepare the store listing.** Use accurate screenshots and descriptions, declare no ads
   or in-app purchases, don't imply affiliation with another product, and provide the
   privacy policy URL.
7. **Keep declarations up to date.** Any future network access, analytics, ads, accounts,
   location, or cloud sync would change the Data safety form and this review.

## Policy notes

- **Privacy policy is mandatory for every app**, including apps that do not access
  personal or sensitive user data. The policy must be linked in Play Console and available
  as a link or text within the app.
- **Data safety:** on-device processing does not count as collection. A transfer made by a
  user through the system file picker, where the user reasonably expects the data to be
  transferred, does not count as sharing. The privacy policy still discloses that exported
  files are handled by the destination chosen by the user.
- **Account deletion:** not applicable because Happi has no account creation. Local
  birthdays, tags, and app data can be deleted in-app, by clearing app storage, or by
  uninstalling.
- **Target API:** the current Play requirement for new apps is API 36 or higher from
  August 31, 2026; the project targets API 37.
- **Residual legal risk:** jurisdiction-specific privacy laws (for example LGPD or GDPR)
  and trademark availability are outside this policy review. Confirm them with legal
  counsel before launch.

## Current status

The app code and its in-app privacy disclosure are ready for these policies. The remaining
items are Play Console configuration, public hosting of the privacy policy, production
signing, and store-listing review. Those items cannot be completed from the repository
alone.
