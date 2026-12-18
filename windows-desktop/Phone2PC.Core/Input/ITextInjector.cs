using Phone2PC.Core.Protocol;

namespace Phone2PC.Core.Input;

public interface ITextInjector
{
    void InsertText(string text, bool useClipboardPaste, bool appendNewline);
    void ApplyLiveDiff(int backspaceCount, string insertText);
    void SendKeyCommand(string key, int repeat);
    string GetActiveWindowTitle();
}

public sealed class DocumentChunkAssembler
{
    private sealed class TransferBuffer
    {
        public int TotalChunks { get; init; }
        public string?[] Parts { get; init; } = Array.Empty<string?>();
        public int ReceivedCount { get; set; }
        public bool UseClipboardPaste { get; set; }
        public bool AppendNewline { get; set; }
        public string Source { get; set; } = "ocr";
    }

    private readonly Dictionary<string, TransferBuffer> _buffers = new();
    private readonly object _lock = new();

    public (bool Complete, string CombinedText, bool UseClipboardPaste, bool AppendNewline, string Source) AddChunk(InnerMessage chunk)
    {
        if (string.IsNullOrEmpty(chunk.TransferId) || chunk.TotalChunks <= 1)
        {
            return (true, chunk.Text ?? string.Empty, chunk.UseClipboardPaste, chunk.AppendNewline, chunk.Source ?? "ocr");
        }

        lock (_lock)
        {
            if (!_buffers.TryGetValue(chunk.TransferId, out var buffer))
            {
                buffer = new TransferBuffer
                {
                    TotalChunks = chunk.TotalChunks,
                    Parts = new string?[chunk.TotalChunks],
                    Source = chunk.Source ?? "ocr"
                };
                _buffers[chunk.TransferId] = buffer;
            }

            if (chunk.ChunkIndex >= 0 && chunk.ChunkIndex < buffer.TotalChunks && buffer.Parts[chunk.ChunkIndex] == null)
            {
                buffer.Parts[chunk.ChunkIndex] = chunk.Text ?? string.Empty;
                buffer.ReceivedCount++;
                buffer.UseClipboardPaste |= chunk.UseClipboardPaste;
                if (chunk.ChunkIndex == buffer.TotalChunks - 1)
                {
                    buffer.AppendNewline = chunk.AppendNewline;
                }
            }

            if (buffer.ReceivedCount >= buffer.TotalChunks)
            {
                _buffers.Remove(chunk.TransferId);
                var combined = string.Concat(buffer.Parts.Select(p => p ?? string.Empty));
                return (true, combined, buffer.UseClipboardPaste, buffer.AppendNewline, buffer.Source);
            }

            return (false, string.Empty, false, false, buffer.Source);
        }
    }
}
