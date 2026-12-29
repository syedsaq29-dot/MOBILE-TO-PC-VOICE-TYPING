using System.ComponentModel;
using System.Windows;
using Phone2PC.Desktop.ViewModels;

namespace Phone2PC.Desktop;

public partial class MainWindow : Window
{
    private readonly MainViewModel _viewModel;
    private bool _allowExit;

    public MainWindow(MainViewModel viewModel)
    {
        InitializeComponent();
        _viewModel = viewModel;
        DataContext = _viewModel;
    }

    public void AllowRealExit()
    {
        _allowExit = true;
    }

    protected override void OnClosing(CancelEventArgs e)
    {
        if (!_allowExit && _viewModel.MinimizeToTray)
        {
            e.Cancel = true;
            Hide();
            return;
        }
        base.OnClosing(e);
    }

    private void PauseToggle_Click(object sender, RoutedEventArgs e) =>
        _viewModel.IsTypingPaused = !_viewModel.IsTypingPaused;

    private void Disconnect_Click(object sender, RoutedEventArgs e) =>
        _viewModel.DisconnectDevice();

    private void HideToTray_Click(object sender, RoutedEventArgs e) => Hide();

    private void ToggleTheme_Click(object sender, RoutedEventArgs e) =>
        _viewModel.ToggleThemeMode();

    private void CopyPairingJson_Click(object sender, RoutedEventArgs e) =>
        _viewModel.CopyPairingJsonToClipboard();

    private void RotateKeys_Click(object sender, RoutedEventArgs e) =>
        _viewModel.RotateSecurityKeys();

    private void SaveRelay_Click(object sender, RoutedEventArgs e) =>
        _viewModel.SaveRelayAndRestart();

    private void ClearHistory_Click(object sender, RoutedEventArgs e) =>
        _viewModel.ClearHistory();

    private void NavDashboard_Click(object sender, RoutedEventArgs e) =>
        _viewModel.SelectedNavIndex = 0;

    private void NavHistory_Click(object sender, RoutedEventArgs e) =>
        _viewModel.SelectedNavIndex = 1;

    private void NavDeviceSettings_Click(object sender, RoutedEventArgs e) =>
        _viewModel.SelectedNavIndex = 2;

    private void NavSecuritySettings_Click(object sender, RoutedEventArgs e) =>
        _viewModel.SelectedNavIndex = 3;

    private void NavDiagnostics_Click(object sender, RoutedEventArgs e) =>
        _viewModel.SelectedNavIndex = 4;
}
