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

        _singleInstanceMutex = new Mutex(true, "Phone2PCDesktopSingleInstance", out bool createdNew);
        if (!createdNew)
        {
            System.Windows.MessageBox.Show(
                "Phone2PC Desktop is already running in the system tray.",
                "Phone2PC",
                MessageBoxButton.OK,
                MessageBoxImage.Information
            );
            Shutdown();
            return;
        }

        _viewModel = new MainViewModel();
        _mainWindow = new MainWindow(_viewModel);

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
        menu.Items.Add("Open Phone2PC Dashboard", null, (_, _) => ShowMainWindow());
        menu.Items.Add("Pause / Resume Typing", null, (_, _) =>
        {
            if (_viewModel != null) _viewModel.IsTypingPaused = !_viewModel.IsTypingPaused;
        });
        menu.Items.Add(new ToolStripSeparator());
        menu.Items.Add("Exit", null, (_, _) => ExitApp());

        Icon trayIcon;
        var icoPath = System.IO.Path.Combine(AppContext.BaseDirectory, "Assets", "phone2pc.ico");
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
            Text = "Phone2PC Desktop",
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
