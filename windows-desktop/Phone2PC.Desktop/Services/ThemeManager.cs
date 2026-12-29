using System.Runtime.InteropServices;
using System.Windows;
using System.Windows.Interop;
using System.Windows.Media;
using Microsoft.Win32;

namespace Phone2PC.Desktop.Services;

public static class ThemeManager
{
    private const int DwmwaUseImmersiveDarkMode = 20;

    [DllImport("dwmapi.dll")]
    private static extern int DwmSetWindowAttribute(IntPtr hwnd, int attr, ref int attrValue, int attrSize);

    public static bool IsSystemDarkMode()
    {
        try
        {
            var value = Registry.GetValue(
                @"HKEY_CURRENT_USER\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize",
                "AppsUseLightTheme",
                1
            );
            return value is int intValue && intValue == 0;
        }
        catch
        {
            return false;
        }
    }

    public static bool ResolveIsDark(string? themeMode) => themeMode?.ToLowerInvariant() switch
    {
        "dark" => true,
        "light" => false,
        _ => IsSystemDarkMode()
    };

    public static void ApplyTheme(string? themeMode, Window? window = null)
    {
        var app = System.Windows.Application.Current;
        if (app == null) return;

        var isDark = ResolveIsDark(themeMode);
        var res = app.Resources;

        if (isDark)
        {
            SetBrush(res, "AppBgBrush", "#0B0F17");
            SetBrush(res, "SidebarBgBrush", "#080C12");
            SetBrush(res, "SidebarCardBrush", "#121826");
            SetBrush(res, "SidebarBorderBrush", "#1E293B");
            SetBrush(res, "SidebarTextBrush", "#E2E8F0");
            SetBrush(res, "SidebarMutedBrush", "#94A3B8");
            SetBrush(res, "SidebarHoverBrush", "#161F30");
            SetBrush(res, "SidebarGhostBgBrush", "#182132");
            SetBrush(res, "SidebarGhostBorderBrush", "#2B374C");
            SetBrush(res, "SidebarGhostFgBrush", "#E2E8F0");

            SetBrush(res, "CardBgBrush", "#131926");
            SetBrush(res, "CardBorderBrush", "#1E293B");
            SetBrush(res, "CardSubBgBrush", "#0F1520");
            SetBrush(res, "DividerBrush", "#1E293B");

            SetBrush(res, "TextPrimaryBrush", "#F1F5F9");
            SetBrush(res, "TextSecondaryBrush", "#CBD5E1");
            SetBrush(res, "TextMutedBrush", "#94A3B8");

            SetBrush(res, "InputBgBrush", "#0E141F");
            SetBrush(res, "InputBorderBrush", "#2B374C");

            SetBrush(res, "TonalBgBrush", "#1A2232");
            SetBrush(res, "TonalFgBrush", "#E2E8F0");
            SetBrush(res, "TonalBorderBrush", "#2A364B");
            SetBrush(res, "TonalHoverBrush", "#232E42");

            SetBrush(res, "PrimaryBgBrush", "#3B82F6");
            SetBrush(res, "PrimaryHoverBrush", "#2563EB");
            SetBrush(res, "PrimaryFgBrush", "#FFFFFF");
            SetBrush(res, "AccentTextBrush", "#60A5FA");
        }
        else
        {
            SetBrush(res, "AppBgBrush", "#F7F8FA");
            SetBrush(res, "SidebarBgBrush", "#0F172A");
            SetBrush(res, "SidebarCardBrush", "#162033");
            SetBrush(res, "SidebarBorderBrush", "#26334A");
            SetBrush(res, "SidebarTextBrush", "#CBD5E1");
            SetBrush(res, "SidebarMutedBrush", "#94A3B8");
            SetBrush(res, "SidebarHoverBrush", "#1E293B");
            SetBrush(res, "SidebarGhostBgBrush", "#1E293B");
            SetBrush(res, "SidebarGhostBorderBrush", "#334155");
            SetBrush(res, "SidebarGhostFgBrush", "#E2E8F0");

            SetBrush(res, "CardBgBrush", "#FFFFFF");
            SetBrush(res, "CardBorderBrush", "#E5E7EB");
            SetBrush(res, "CardSubBgBrush", "#F9FAFB");
            SetBrush(res, "DividerBrush", "#F1F5F9");

            SetBrush(res, "TextPrimaryBrush", "#0F172A");
            SetBrush(res, "TextSecondaryBrush", "#334155");
            SetBrush(res, "TextMutedBrush", "#64748B");

            SetBrush(res, "InputBgBrush", "#FFFFFF");
            SetBrush(res, "InputBorderBrush", "#D1D5DB");

            SetBrush(res, "TonalBgBrush", "#F1F5F9");
            SetBrush(res, "TonalFgBrush", "#1E293B");
            SetBrush(res, "TonalBorderBrush", "#E2E8F0");
            SetBrush(res, "TonalHoverBrush", "#E2E8F0");

            SetBrush(res, "PrimaryBgBrush", "#2563EB");
            SetBrush(res, "PrimaryHoverBrush", "#1D4ED8");
            SetBrush(res, "PrimaryFgBrush", "#FFFFFF");
            SetBrush(res, "AccentTextBrush", "#2563EB");
        }

        if (window != null)
        {
            ApplyWindowTitleBarTheme(window, isDark);
        }
    }

    public static void ApplyWindowTitleBarTheme(Window window, bool isDark)
    {
        try
        {
            var handle = new WindowInteropHelper(window).EnsureHandle();
            int darkFlag = isDark ? 1 : 0;
            DwmSetWindowAttribute(handle, DwmwaUseImmersiveDarkMode, ref darkFlag, sizeof(int));
        }
        catch
        {
            // Older Windows builds safely ignore DWM dark title bar attribute.
        }
    }

    private static void SetBrush(ResourceDictionary resources, string key, string hex)
    {
        var color = (System.Windows.Media.Color)System.Windows.Media.ColorConverter.ConvertFromString(hex);
        var brush = new SolidColorBrush(color);
        brush.Freeze();
        resources[key] = brush;
    }
}
