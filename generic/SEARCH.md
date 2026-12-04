# Search in the generic variant (issue #9)

Search here is local first, and honest about what it is:

- **App search.** Typing in the app drawer searches installed apps on the
  device (`DefaultAppSearchAlgorithm`, generic overlay copy). No network,
  no account, no Google. This already worked; what was broken is that it
  was the *only* thing search could do, and everything else ended at a
  "No apps found" wall.
- **Web search, only the user's own.** Settings -> Search -> Web search
  provider holds a URL template the user types themselves, with `{query}`
  where the search terms go (for example the search page of their own
  Acreetionious instance). Empty by default; nothing is pre-filled and
  there is no built-in provider or Google default. While a valid template
  (non-empty, containing `{query}`) is set, drawer search results end
  with a "Search the web for ..." row (`WebSearch` +
  `BaseAllAppsAdapter.VIEW_TYPE_WEB_SEARCH`, both generic overlay
  copies). Tapping the row -- and only tapping it -- opens the URL in the
  user's browser via ACTION_VIEW. A template without `{query}` counts as
  not configured: no row is shown.
- **What was removed.** The generic default workspaces no longer ship
  the "Google" folder (nine Google app shortcuts) or the Play Store
  shortcut. On a Google-free phone both were dead controls in the
  out-of-box layout. Nothing was hardcoded in their place. This affects
  fresh installs / new users only; existing workspaces are untouched.
- **Checked, not broken.** The workspace QSB slot shows At A Glance, not
  the Google search widget (issue #2); the hotseat QSB layout in this
  base is an empty view; At A Glance uses generic calendar intents; the
  Settings "Suggestions" screen removes itself when Google's
  `com.google.android.as` is absent (it is a deep link into Google's
  settings, so vanishing is correct); widget picker search is a local
  filter; drawer predictions are local (issue #3).

The Search settings live in their own category at the root of
`launcher_preferences.xml` -- never inside `pref_suggestions`, which
SettingsActivity deletes on Google-free phones (issue #8).
