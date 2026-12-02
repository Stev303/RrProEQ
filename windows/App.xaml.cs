using System.IO;
using System.Windows;
using System.Windows.Interop;
using System.Windows.Media;
using System.Windows.Threading;

namespace RrProEQ.Windows;

public partial class App : Application
{
    private void OnApplicationStartup(object sender, StartupEventArgs e)
    {
        AppDomain.CurrentDomain.UnhandledException += (_, args) =>
        {
            if (args.ExceptionObject is Exception ex)
                ReportFatalCrash(ex, "AppDomain.UnhandledException");
        };

        TaskScheduler.UnobservedTaskException += (_, args) =>
        {
            args.SetObserved();
        };

        try
        {
            // Force software rendering fallback if hardware tier is 0 or dual-GPU context fails
            if (RenderCapability.Tier >> 16 == 0)
            {
                RenderOptions.ProcessRenderMode = RenderMode.SoftwareOnly;
            }

            var mainWindow = new MainWindow();
            MainWindow = mainWindow;
            mainWindow.Show();
        }
        catch (Exception ex)
        {
            ReportFatalCrash(ex, "Startup");
            Shutdown(1);
        }
    }

    private void OnDispatcherUnhandledException(object sender, DispatcherUnhandledExceptionEventArgs e)
    {
        ReportFatalCrash(e.Exception, "UI Dispatcher");
        e.Handled = true;
    }

    private static void ReportFatalCrash(Exception ex, string source)
    {
        try
        {
            string logDir = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "RrProEQ"
            );
            Directory.CreateDirectory(logDir);
            string logPath = Path.Combine(logDir, "crash.log");
            string entry = $"[{DateTime.Now:yyyy-MM-dd HH:mm:ss}] ({source})\n{ex}\n----------------------------------------\n";
            File.AppendAllText(logPath, entry);

            MessageBox.Show(
                $"Terjadi kendala saat menjalankan Rr Pro EQ ({source}):\n\n{ex.Message}\n\nDetail log disimpan di:\n{logPath}",
                "Rr Pro EQ — Diagnostic Notice",
                MessageBoxButton.OK,
                MessageBoxImage.Warning
            );
        }
        catch
        {
            MessageBox.Show(
                $"Terjadi kendala saat menjalankan Rr Pro EQ:\n\n{ex.Message}",
                "Rr Pro EQ — Error",
                MessageBoxButton.OK,
                MessageBoxImage.Error
            );
        }
    }
}
