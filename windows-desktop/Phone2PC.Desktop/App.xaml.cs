using System.Drawing;
using System.Windows;
using System.Windows.Forms;
using Phone2PC.Desktop.ViewModels;

namespace Phone2PC.Desktop;

public partial class App : System.Windows.Application
{
    private Mutex? _singleInstanceMutex;
    private NotifyIcon? _trayIcon;
    private MainViewModel? _viewModel;
    private MainWindow? _mainWindow;

    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);

        _singleInstanceMutex = new Mutex(false, "NexvoraDesktopSingleInstance");
        bool hasHandle;
        try
        {
            hasHandle = _singleInstanceMutex.WaitOne(2000, false);
        }
        catch (AbandonedMutexException)
        {
            hasHandle = true;
        }
        if (!hasHandle)
        {
            System.Windows.MessageBox.Show(
                "NEXVORA Desktop is already running in the system tray.",
                "NEXVORA Desktop",
                MessageBoxButton.OK,
                MessageBoxImage.Information
            );
            Shutdown();
            return;
        }

        _viewModel = new MainViewModel();
        _mainWindow = new MainWindow(_viewModel);
        Phone2PC.Desktop.Services.ThemeManager.ApplyTheme(_viewModel.ThemeMode, _mainWindow);

        SetupTrayIcon();

        var startMinimized = e.Args.Contains("--minimized", StringComparer.OrdinalIgnoreCase);
        if (!startMinimized)
        {
            _mainWindow.Show();
        }
    }

    private void SetupTrayIcon()
    {
        var menu = new ContextMenuStrip();
        menu.Items.Add("Open NEXVORA Dashboard", null, (_, _) => ShowMainWindow());
        menu.Items.Add("Pause / Resume Typing", null, (_, _) =>
        {
            if (_viewModel != null) _viewModel.IsTypingPaused = !_viewModel.IsTypingPaused;
        });
        menu.Items.Add(new ToolStripSeparator());
        menu.Items.Add("Exit NEXVORA", null, (_, _) => ExitApp());

        Icon trayIcon;
        var icoPath = System.IO.Path.Combine(AppContext.BaseDirectory, "Assets", "nexvora.ico");
        if (System.IO.File.Exists(icoPath))
        {
            trayIcon = new Icon(icoPath);
        }
        else
        {
            trayIcon = SystemIcons.Application;
        }

        _trayIcon = new NotifyIcon
        {
            Text = "NEXVORA Desktop — Connect Beyond Limits.",
            Icon = trayIcon,
            Visible = true,
            ContextMenuStrip = menu
        };
        _trayIcon.DoubleClick += (_, _) => ShowMainWindow();
    }

    private void ShowMainWindow()
    {
        if (_mainWindow == null) return;
        _mainWindow.Show();
        if (_mainWindow.WindowState == WindowState.Minimized)
        {
            _mainWindow.WindowState = WindowState.Normal;
        }
        _mainWindow.Activate();
    }

    private void ExitApp()
    {
        _trayIcon?.Dispose();
        _mainWindow?.AllowRealExit();
        _mainWindow?.Close();
        _viewModel?.Dispose();
        _singleInstanceMutex?.ReleaseMutex();
        _singleInstanceMutex?.Dispose();
        Shutdown();
    }
}
