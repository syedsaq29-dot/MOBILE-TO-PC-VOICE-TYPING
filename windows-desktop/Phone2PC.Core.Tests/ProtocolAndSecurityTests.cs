using System.Security.Cryptography;
using Phone2PC.Core.Input;
using Phone2PC.Core.Protocol;
using Phone2PC.Core.Security;
using Xunit;

namespace Phone2PC.Core.Tests;

public sealed class ProtocolAndSecurityTests
{
    [Fact]
    public void AesGcm_RoundTrip_PreservesUnicodeAndKannadaHindiText()
    {
        var key = CryptoService.GenerateKeyBase64();
        const string sample = "Dear Sir, ನಮಸ್ಕಾರ! नमस्ते। Line 1\nLine 2";

        var (nonce, cipher) = CryptoService.Encrypt(sample, key);
        var decrypted = CryptoService.Decrypt(nonce, cipher, key);

        Assert.Equal(sample, decrypted);
    }

    [Fact]
    public void AesGcm_TamperedCiphertext_ThrowsCryptographicException()
    {
        var key = CryptoService.GenerateKeyBase64();
        var (nonce, cipher) = CryptoService.Encrypt("Secret document text", key);

        var bytes = Convert.FromBase64String(cipher);
        bytes[0] ^= 0xFF;
        var tampered = Convert.ToBase64String(bytes);

        Assert.ThrowsAny<CryptographicException>(() => CryptoService.Decrypt(nonce, tampered, key));
    }

    [Fact]
    public void DeduplicationCache_RejectsDuplicateIds()
    {
        var cache = new DeduplicationCache(maxEntries: 3);
        Assert.True(cache.TryAccept("m1"));
        Assert.False(cache.TryAccept("m1"));
        Assert.True(cache.TryAccept("m2"));
        Assert.True(cache.TryAccept("m3"));
        Assert.True(cache.TryAccept("m4"));
        // m1 was evicted after capacity 3
        Assert.True(cache.TryAccept("m1"));
    }

    [Fact]
    public void DocumentChunkAssembler_ReassemblesOutOfOrderChunks()
    {
        var assembler = new DocumentChunkAssembler();
        var c2 = new InnerMessage
        {
            Id = "tx-1",
            TransferId = "tx",
            ChunkIndex = 1,
            TotalChunks = 2,
            Text = "World!",
            AppendNewline = true,
            UseClipboardPaste = true,
            Source = "ocr"
        };
        var c1 = new InnerMessage
        {
            Id = "tx-0",
            TransferId = "tx",
            ChunkIndex = 0,
            TotalChunks = 2,
            Text = "Hello ",
            Source = "ocr"
        };

        var r1 = assembler.AddChunk(c2);
        Assert.False(r1.Complete);

        var r2 = assembler.AddChunk(c1);
        Assert.True(r2.Complete);
        Assert.Equal("Hello World!", r2.CombinedText);
        Assert.True(r2.AppendNewline);
        Assert.True(r2.UseClipboardPaste);
    }
}
