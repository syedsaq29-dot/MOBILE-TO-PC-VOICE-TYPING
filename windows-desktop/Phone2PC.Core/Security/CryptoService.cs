using System.Security.Cryptography;
using System.Text;

namespace Phone2PC.Core.Security;

public static class CryptoService
{
    private const int KeyBytes = 32;
    private const int NonceBytes = 12;
    private const int TagBytes = 16;

    public static string GenerateKeyBase64()
    {
        var key = RandomNumberGenerator.GetBytes(KeyBytes);
        return Convert.ToBase64String(key);
    }

    public static string GenerateAuthToken(int length = 32)
    {
        const string alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
        var bytes = RandomNumberGenerator.GetBytes(length);
        var chars = new char[length];
        for (int i = 0; i < length; i++)
        {
            chars[i] = alphabet[bytes[i] % alphabet.Length];
        }
        return new string(chars);
    }

    public static bool ConstantTimeEquals(string? a, string? b)
    {
        if (string.IsNullOrEmpty(a) || string.IsNullOrEmpty(b)) return false;
        var bytesA = Encoding.UTF8.GetBytes(a);
        var bytesB = Encoding.UTF8.GetBytes(b);
        return CryptographicOperations.FixedTimeEquals(bytesA, bytesB);
    }

    public static (string NonceBase64, string CiphertextBase64) Encrypt(string plaintext, string base64Key)
    {
        var key = Convert.FromBase64String(base64Key);
        if (key.Length != KeyBytes)
            throw new ArgumentException($"AES-256 key must be 32 bytes, got {key.Length}");

        var nonce = RandomNumberGenerator.GetBytes(NonceBytes);
        var plainBytes = Encoding.UTF8.GetBytes(plaintext);
        var cipherBytes = new byte[plainBytes.Length];
        var tag = new byte[TagBytes];

        using var aesGcm = new AesGcm(key, TagBytes);
        aesGcm.Encrypt(nonce, plainBytes, cipherBytes, tag);

        var combined = new byte[cipherBytes.Length + TagBytes];
        Buffer.BlockCopy(cipherBytes, 0, combined, 0, cipherBytes.Length);
        Buffer.BlockCopy(tag, 0, combined, cipherBytes.Length, TagBytes);

        return (Convert.ToBase64String(nonce), Convert.ToBase64String(combined));
    }

    public static string Decrypt(string nonceBase64, string ciphertextBase64, string base64Key)
    {
        var key = Convert.FromBase64String(base64Key);
        if (key.Length != KeyBytes)
            throw new ArgumentException($"AES-256 key must be 32 bytes, got {key.Length}");

        var nonce = Convert.FromBase64String(nonceBase64);
        var combined = Convert.FromBase64String(ciphertextBase64);
        if (combined.Length < TagBytes)
            throw new CryptographicException("Ciphertext too short");

        var cipherLen = combined.Length - TagBytes;
        var cipherBytes = new byte[cipherLen];
        var tag = new byte[TagBytes];
        Buffer.BlockCopy(combined, 0, cipherBytes, 0, cipherLen);
        Buffer.BlockCopy(combined, cipherLen, tag, 0, TagBytes);

        var plainBytes = new byte[cipherLen];
        using var aesGcm = new AesGcm(key, TagBytes);
        aesGcm.Decrypt(nonce, cipherBytes, tag, plainBytes);

        return Encoding.UTF8.GetString(plainBytes);
    }
}
