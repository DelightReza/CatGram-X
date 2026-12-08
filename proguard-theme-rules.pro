# ProGuard rules to keep theme system classes
# These classes are generated at build time by GenerateThemesTask
# and are referenced dynamically via ThemeSet.loadTheme() switch statement

# Keep all theme-related classes
-keep class org.thunderdog.challegram.theme.** { *; }

# Keep all generated theme classes explicitly
-keep class org.thunderdog.challegram.theme.builtin.** { *; }

# Keep generated theme ID/Color/Property annotation classes
-keep class org.thunderdog.challegram.theme.ThemeId { *; }
-keep class org.thunderdog.challegram.theme.PropertyId { *; }
-keep class org.thunderdog.challegram.theme.ColorId { *; }
-keep class org.thunderdog.challegram.theme.ColorIdTinted { *; }
-keep class org.thunderdog.challegram.theme.PorterDuffColorId { *; }
-keep class org.thunderdog.challegram.theme.FallbackColorId { *; }

# Keep generated ThemeProperties and ThemeColors classes
-keep class org.thunderdog.challegram.theme.ThemeProperties { *; }
-keep class org.thunderdog.challegram.theme.ThemeColors { *; }

# Keep ThemeBubbleOverride
-keep class org.thunderdog.challegram.theme.builtin.ThemeBubbleOverride { *; }

# Keep all builtin theme implementations
-keep class org.thunderdog.challegram.theme.builtin.ThemeClassic { *; }
-keep class org.thunderdog.challegram.theme.builtin.ThemeDefault { *; }
-keep class org.thunderdog.challegram.theme.builtin.ThemeCyan { *; }
-keep class org.thunderdog.challegram.theme.builtin.ThemeGreen { *; }
-keep class org.thunderdog.challegram.theme.builtin.ThemeOrange { *; }
-keep class org.thunderdog.challegram.theme.builtin.ThemePink { *; }
-keep class org.thunderdog.challegram.theme.builtin.ThemeRed { *; }
-keep class org.thunderdog.challegram.theme.builtin.ThemeWhiteBlack { *; }
-keep class org.thunderdog.challegram.theme.builtin.ThemeNightBlue { *; }
-keep class org.thunderdog.challegram.theme.builtin.ThemeNightBlack { *; }
-keep class org.thunderdog.challegram.theme.builtin.ThemeBlackWhite { *; }

# Keep core theme classes
-keep class org.thunderdog.challegram.theme.ThemeObject { *; }
-keep class org.thunderdog.challegram.theme.ThemeInherited { *; }
-keep class org.thunderdog.challegram.theme.ThemeCustom { *; }
-keep class org.thunderdog.challegram.theme.ThemeTemporary { *; }
-keep class org.thunderdog.challegram.theme.ThemeSet { *; }
-keep class org.thunderdog.challegram.theme.ThemeManager { *; }
-keep class org.thunderdog.challegram.theme.ThemeDelegate { *; }
-keep class org.thunderdog.challegram.theme.Theme { *; }