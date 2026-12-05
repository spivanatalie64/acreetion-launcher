# Acreetion Launcher feed panel (issue #4)

A Google-free alternative to the Google Discover / minus-one panel,
for the generic variant. Branch: `feature/1.04-feed-panel`.

## Provider choice

| Provider | License | Self-host | Client API | Verdict |
|---|---|---|---|---|
| **Miniflux** | Apache-2.0 | Yes (single Go binary + PostgreSQL) | Own REST API, documented, `X-Auth-Token` API keys | **Chosen** |
| FreshRSS | AGPL-3.0 | Yes | Google Reader API (legacy protocol, ClientLogin exchanges an API *password* for a token, plaintext stream formats) | Rejected: workable, worse fit |
| NewsBlur | MIT | Yes, heavy (Mongo/ES/Redis) | Own API | Rejected: hosted-service-first |
| CommaFeed | Apache-2.0 | Yes | REST API | Rejected: smaller community/client ecosystem |
| Tiny Tiny RSS | GPL | Yes | Plugin API | Rejected: smaller mobile-client ecosystem |

Why Miniflux: a purpose-built, stable, documented REST API
(`GET /v1/entries?status=unread&order=published_at&direction=desc&limit=30`,
entries carry title, URL, published_at, feed title, content) and scoped,
revocable API keys instead of password exchange. The user points the
launcher at THEIR instance; there is no dependence on a hosted service,
no Google involvement, and no tracking by design.

Fallback: **direct RSS/Atom mode** -- the user lists feed URLs and the
launcher fetches and parses them itself (`RssParser`, framework
XmlPullParser). No server, no account.

## How it works (plain language)

Your stories come from a feed reader you control. Either you run (or
have an account on) a Miniflux server and the launcher asks it for your
unread articles, or you give the launcher RSS feed addresses and it
asks those websites directly. Requests go only to your Miniflux
instance and, in RSS mode, to the feed sites themselves. Your API key
and feed list stay in the app's private storage on the phone. The last
batch of stories is saved on the phone (app-private files dir, max 50
items) so the panel still shows them with no connection. Google plays
no part in any of it. The same explanation appears in the panel's
setup card, in Launcher Settings ("How the feed works"), and on the
download page.

## Architecture (all inside `generic/`, zero shared-source edits)

- `acreetion/AcreetionLauncher.java` -- `extends Launcher`, overrides
  `getDefaultOverlay()`; the generic manifest's HOME activity points
  here.
- `acreetion/FeedOverlayManager.java` -- implements the stock
  `LauncherOverlayManager.LauncherOverlay` contract in-process: owns
  the panel view in the DragLayer, translates it with overlay scroll
  progress, settles open past 25% progress, honors `openOverlay()` /
  `hideOverlay()` (back button), and registers/unregisters the -1
  overlay with Workspace when the Settings toggle changes.
- `acreetion/FeedPanelView.java` -- header (title, Refresh, Close),
  status line, scrollable card list (source, age, headline, excerpt,
  thumbnail when the feed provides one), tap opens the article in the
  user's browser. Honest states: setup card when unconfigured, error +
  cached stories on failure, empty state when there are no stories.
- `acreetion/FeedClient.java` -- Miniflux REST client + fetch
  orchestration (HttpURLConnection, no new dependencies).
- `acreetion/RssParser.java` -- RSS 2.0 / Atom parser.
- `acreetion/FeedCache.java` -- on-device JSON cache.
- `acreetion/FeedItem.java` -- shared story model.

Settings (in the overlay `launcher_preferences.xml`): master switch
`pref_enable_feed_panel` (default OFF -- nothing is fetched until it
is on and a provider is configured), provider list
`pref_feed_provider`, Miniflux URL + API key, RSS URL list, refresh
interval, and the how-it-works entry. The dead Google
`pref_enable_minus_one` switch was removed from the overlay
preference screen in this branch (in the generic build it toggled a
Google panel that does not exist here).

## Permissions change -- deliberate and documented

This feature adds `INTERNET` and `ACCESS_NETWORK_STATE` to the generic
manifest. They are the variant's first network permissions (v1.0-1.2
shipped with no INTERNET permission, and the download page / F-Droid
text said so). All fetching is gated behind the feed toggle plus a
configured provider, and requests go only to the user's configured
endpoints. Every public claim of "no INTERNET permission" was updated
in the same release (download page, F-Droid description). Cleartext
HTTP is blocked by the platform default at targetSdk 35, so providers
and feeds must be HTTPS.

## Update -- issue #11 (1.7-generic): Acreetion News becomes the default provider

The provider list gains a third entry, and it becomes the default:
**Acreetion News**, our own aggregator at https://news.nataliespiva.us
(`GET /api/stories`). The aggregator gathers a curated set of public
RSS feeds server-side (BBC World, NPR, The Guardian, Al Jazeera, DW,
Ars Technica, The Verge, Hacker News, ScienceDaily, NASA) about every
30 minutes and serves normalized JSON. It is a public AcreetionOS
project service -- the same standing as the F-Droid repo -- not a
personal server, and it needs no account or key, so the feed now works
on the first swipe with no setup. Miniflux and Direct RSS remain as
alternatives in the same provider list, unchanged.

With Acreetion News selected, story fetches go to
news.nataliespiva.us and nowhere else (thumbnails still load from the
publishers own image hosts, as in every mode). Settings copy ("How the
feed works") says exactly this, including that switching providers
changes where stories come from.

Migration: 1.4-1.6 defaulted the provider preference to "rss", a value
that could be persisted for users who never chose a provider. An "rss"
value with no feed addresses was never a working setup, so on first
run of 1.7 it moves to the new default; an "rss" value WITH addresses
and any Miniflux value are real choices and are untouched
(FeedClient.migrateDefaultProvider). The on-device cache now records
which provider produced it, so a provider switch never presents the
old providers stories as the new providers saved batch -- a mismatch
forces a fresh fetch.
