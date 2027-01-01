# Catalogue and EPG flow — static APK findings

## Scope and evidence

This is a selected method-reference map from the supplied JioTV+ 6.0.10 APK's classes5.dex. The obfuscated network class is LJ1/p2; its inspected methods construct Ktor requests and deserialize app-owned models. This is not a live API trace, and the route names below are described semantically rather than publishing full service URLs.

## Confirmed request families

| DEX method | Observed operation | Request/response evidence |
|---|---|---|
| LJ1/p2 -> J(...) | Screen/page data | GET request; page number and kids-mode query values; returns ScreenModel. |
| LJ1/p2 -> m(...) | Category screen data | GET request; constructs a screen/category path; returns CategoryModel. |
| LJ1/p2 -> s(...) | EPG/program data | GET request; query fields include page number and EPG show ID; returns a screen model. |
| LJ1/p2 -> t(...) | EPG filters | GET request; returns EpgFilterResponse. |
| LJ1/p2 -> o(...) | Classic TV guide categories | GET request; returns ClassicTvGuideCategoriesResponse. |
| LJ1/p2 -> u(...) | User favourites/groups | GET request; includes user/favourite path components and group-related query data; returns a screen model. |
| LJ1/p2 -> v(...) | Recommendations | GET request; builds a recommendation/screen path using API version V3; returns a screen model. |

The request builders use configuration-derived API versions and a shared set of headers. The inspected methods include page/platform/feature/signature metadata; authenticated methods additionally carry session, subscriber, device, or access-token fields. Header names and request field categories are evidence, not permission to reproduce their values.

## Dynamic home and screen configuration

The APK contains JioTvPlusConfig, ScreenModel, CategoryModel, PageConfig, RailConfig, and RailLayoutConfig model/configuration types. The app's screen manager (LJ1/U5) consumes screen items, categories, dynamic slider configuration, and refresh intervals. This supports a server-driven home/catalogue architecture rather than a fixed list of hardcoded rails.

The app initialises and fetches Remote Config from application startup and again from the Activity resume path. This means configuration and content requests are distinct concerns: a successful Remote Config fetch does not prove the catalogue request succeeded.

## Entitlements and content state

The model inventory includes channel/content flags and labels for premium status, non-subscriber availability, restrictions, playback allowance, device limits, provider/vendor, current and next programmes, and deep links. Preserve these distinctions in the reconstruction. Do not present every channel as playable, infer access from a visible card, or bypass service-side restrictions.

## Unlinked route strings

The DEX string table contains additional route-like strings associated with live-channel, channel-list, device-security, search, and content operations. In this pass, not all of those literals could be tied to a concrete Ktor request method and caller. They are therefore unlinked string evidence, not confirmed active API calls. Do not build a client from those strings alone.

## What remains unknown

- Whether the original service currently returns catalogue/EPG data to a phone-class client.
- Which screen/page IDs are valid for the user's account and current Remote Config.
- Whether the classic guide, live channel list, catch-up, and search paths are active for this app build.
- Pagination, caching, refresh timing, error semantics, and entitlement response behaviour at runtime.
- Whether any API family is officially documented or supported for independent phone clients.

**Implementation decision:** build catalogue and EPG domain models from verified response contracts only. Keep mock/demo data visibly labelled and isolate any future authorised service integration behind Kotlin repositories.
