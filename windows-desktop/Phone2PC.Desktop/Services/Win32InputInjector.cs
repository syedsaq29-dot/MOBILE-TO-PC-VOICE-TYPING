using System.Runtime.InteropServices;
using System.Text;
using Phone2PC.Core.Input;

namespace Phone2PC.Desktop.Services;

public sealed class Win32InputInjector : ITextInjector
{
    private const uint INPUT_KEYBOARD = 1;
    private const uint KEYEVENTF_KEYUP = 0x0002;
    private const uint KEYEVENTF_UNICODE = 0x0004;

    private const ushort VK_BACK = 0x08;
    private const ushort VK_TAB = 0x09;
    private const ushort VK_RETURN = 0x0D;
    private const ushort VK_CONTROL = 0x11;
    private const ushort VK_SPACE = 0x20;
    private const ushort VK_A = 0x41;
    private const ushort VK_C = 0x43;
    private const ushort VK_V = 0x56;
    private const ushort VK_Z = 0x5A;

    [StructLayout(LayoutKind.Sequential)]
    private struct INPUT
    {
        public uint type;
        public InputUnion U;
    }

    [StructLayout(LayoutKind.Explicit)]
    private struct InputUnion
    {
        [FieldOffset(0)] public MOUSEINPUT mi;
        [FieldOffset(0)] public KEYBDINPUT ki;
        [FieldOffset(0)] public HARDWAREINPUT hi;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct MOUSEINPUT
    {
        public int dx;
        public int dy;
        public uint mouseData;
        public uint dwFlags;
        public uint time;
        public IntPtr dwExtraInfo;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct KEYBDINPUT
    {
        public ushort wVk;
        public ushort wScan;
        public uint dwFlags;
        public uint time;
        public IntPtr dwExtraInfo;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct HARDWAREINPUT
    {
        public uint uMsg;
        public ushort wParamL;
        public ushort wParamH;
    }

    [DllImport("user32.dll", SetLastError = true)]
    private static extern uint SendInput(uint nInputs, INPUT[] pInputs, int cbSize);

    [DllImport("user32.dll")]
    private static extern IntPtr GetForegroundWindow();

    [DllImport("user32.dll", CharSet = CharSet.Unicode)]
    private static extern int GetWindowText(IntPtr hWnd, StringBuilder text, int count);

    public string GetActiveWindowTitle()
    {
        var hwnd = GetForegroundWindow();
        if (hwnd == IntPtr.Zero) return "Desktop";
        var sb = new StringBuilder(256);
        var len = GetWindowText(hwnd, sb, sb.Capacity);
        return len > 0 ? sb.ToString() : "Active Window";
    }

    public void InsertText(string text, bool useClipboardPaste, bool appendNewline)
    {
        if (string.IsNullOrEmpty(text) && !appendNewline) return;

        if (useClipboardPaste && text.Length > 0)
        {
            PasteTextViaClipboard(text);
            if (appendNewline) SendVirtualKey(VK_RETURN, 1);
            return;
        }

        TypeUnicodeString(text);
        if (appendNewline) SendVirtualKey(VK_RETURN, 1);
    }

    public void ApplyLiveDiff(int backspaceCount, string insertText)
    {
        if (backspaceCount > 0)
        {
            SendVirtualKey(VK_BACK, Math.Min(backspaceCount, 200));
        }
        if (!string.IsNullOrEmpty(insertText))
        {
            TypeUnicodeString(insertText);
        }
    }

    public void SendKeyCommand(string key, int repeat)
    {
        var count = Math.Clamp(repeat, 1, 50);
        switch (key)
        {
            case "ENTER":
                SendVirtualKey(VK_RETURN, count);
                break;
            case "BACKSPACE":
                SendVirtualKey(VK_BACK, count);
                break;
            case "TAB":
                SendVirtualKey(VK_TAB, count);
                break;
            case "SPACE":
                SendVirtualKey(VK_SPACE, count);
                break;
            case "SELECT_ALL":
                SendCtrlCombo(VK_A);
                break;
            case "CLEAR_ALL":
                SendCtrlCombo(VK_A);
                Thread.Sleep(25);
                SendVirtualKey(VK_BACK, 1);
                break;
            case "UNDO":
                SendCtrlCombo(VK_Z);
                break;
            case "COPY":
                SendCtrlCombo(VK_C);
                break;
            case "PASTE":
                SendCtrlCombo(VK_V);
                break;
        }
    }

    private static void PasteTextViaClipboard(string text)
    {
        var normalized = text.Replace("\r\n", "\n").Replace("\n", Environment.NewLine);
        var done = new ManualResetEventSlim(false);
        var thread = new Thread(() =>
        {
            try
            {
                System.Windows.Clipboard.SetText(normalized);
            }
            finally
            {
                done.Set();
            }
        });
        thread.SetApartmentState(ApartmentState.STA);
        thread.Start();
        done.Wait(1500);
        Thread.Sleep(35);
        SendCtrlCombo(VK_V);
    }

    private static void TypeUnicodeString(string text)
    {
        var inputs = new List<INPUT>(text.Length * 2);
        for (int i = 0; i < text.Length; i++)
        {
            var ch = text[i];
            if (ch == '\r') continue;
            if (ch == '\n')
            {
                inputs.Add(KeyDown(VK_RETURN));
                inputs.Add(KeyUp(VK_RETURN));
            }
            else
            {
                inputs.Add(UnicodeDown(ch));
                inputs.Add(UnicodeUp(ch));
            }
        }
        if (inputs.Count > 0)
        {
            SendInput((uint)inputs.Count, inputs.ToArray(), Marshal.SizeOf<INPUT>());
        }
    }

    private static void SendVirtualKey(ushort vk, int repeat)
    {
        var inputs = new INPUT[repeat * 2];
        for (int i = 0; i < repeat; i++)
        {
            inputs[i * 2] = KeyDown(vk);
            inputs[i * 2 + 1] = KeyUp(vk);
        }
        SendInput((uint)inputs.Length, inputs, Marshal.SizeOf<INPUT>());
    }

    private static void SendCtrlCombo(ushort vk)
    {
        var inputs = new[]
        {
            KeyDown(VK_CONTROL),
            KeyDown(vk),
            KeyUp(vk),
            KeyUp(VK_CONTROL)
        };
        SendInput((uint)inputs.Length, inputs, Marshal.SizeOf<INPUT>());
    }

    private static INPUT KeyDown(ushort vk) => new()
    {
        type = INPUT_KEYBOARD,
        U = new InputUnion { ki = new KEYBDINPUT { wVk = vk } }
    };

    private static INPUT KeyUp(ushort vk) => new()
    {
        type = INPUT_KEYBOARD,
        U = new InputUnion { ki = new KEYBDINPUT { wVk = vk, dwFlags = KEYEVENTF_KEYUP } }
    };

    private static INPUT UnicodeDown(char ch) => new()
    {
        type = INPUT_KEYBOARD,
        U = new InputUnion { ki = new KEYBDINPUT { wScan = ch, dwFlags = KEYEVENTF_UNICODE } }
    };

    private static INPUT UnicodeUp(char ch) => new()
    {
        type = INPUT_KEYBOARD,
        U = new InputUnion { ki = new KEYBDINPUT { wScan = ch, dwFlags = KEYEVENTF_UNICODE | KEYEVENTF_KEYUP } }
    };
}
