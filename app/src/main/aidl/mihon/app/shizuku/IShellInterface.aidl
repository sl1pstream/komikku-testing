package mihon.app.shizuku;

// KMK -->
import android.content.IntentSender;
// KMK <--

interface IShellInterface {
    void install(in AssetFileDescriptor apk) = 1;

    // KMK -->
    void uninstall(String packageName, in IntentSender statusSender) = 2;
    // KMK <--

    void destroy() = 16777114;
}
