package com.example.chatbot.data.ondevice

/**
 * Pure-Kotlin WordPiece tokenizer that mirrors the HuggingFace
 * `AutoTokenizer` used during training.
 *
 * ### Why commonMain?
 *
 * The tokenization logic (vocab lookup + WordPiece algorithm) is pure
 * data-structure code with no platform dependency. Placing it in
 * commonMain lets both Android and iOS actuals share the exact same
 * tokenization path — critical for inference accuracy.  Only the
 * *vocab-loading* step (reading `vocab.txt` from assets/bundle) is
 * platform-specific and lives in the [NerClient] actuals.
 *
 * ### Training alignment
 *
 * The training script (`ml/train_ner_colab.py`) uses:
 *   ```python
 *   tokenizer = AutoTokenizer.from_pretrained("boltuix/NeuroBERT-Mini")
 *   tokenizer(words, is_split_into_words=True, ...)
 *   ```
 * This means HuggingFace first receives the already-whitespace-split
 * words (exactly what we produce in [tokenize] step 1), and then runs
 * WordPiece per word.  Lowercasing is applied by the base BERT tokenizer
 * before vocab lookup, so we do the same here.
 *
 * ### WordPiece algorithm
 *
 *  1. Lowercase the word.
 *  2. Try to find the longest prefix of the remaining string that is in
 *     the vocab.  For the first piece the candidate is the bare string;
 *     for subsequent pieces it gets the `##` prefix.
 *  3. If no prefix exists at all, the whole word maps to `[UNK]`.
 *  4. Repeat from the end of the matched prefix until the word is fully
 *     consumed.
 *
 * @param vocabLines Lines of `vocab.txt` — one token per line.  The
 *   token's line index (0-based) is its ID.
 */
class WordPieceTokenizer(vocabLines: List<String>) {

    private val vocab: Map<String, Int> = buildMap(vocabLines.size) {
        vocabLines.forEachIndexed { idx, token -> put(token, idx) }
    }

    val padId: Int = vocab["[PAD]"] ?: 0
    val unkId: Int = vocab["[UNK]"] ?: 100
    val clsId: Int = vocab["[CLS]"] ?: 101
    val sepId: Int = vocab["[SEP]"] ?: 102

    /**
     * Tokenize [text] into a fixed-length BERT input suitable for ONNX
     * Runtime.
     *
     * The returned arrays are all exactly [maxLength] elements long:
     *  - `inputIds`      — token IDs with [CLS] prefix and [SEP] suffix,
     *    [PAD]-padded to [maxLength].
     *  - `attentionMask` — 1 for real tokens, 0 for padding.
     *  - `tokenTypeIds`  — all zeros (single sequence, no segment B).
     *  - `wordIds`       — the word index each token belongs to, or
     *    `null` for special / padding tokens.
     *  - `words`         — the whitespace-split words from [text].
     */
    fun tokenize(text: String, maxLength: Int = 128): TokenizerOutput {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

        val tokenIds   = mutableListOf<Long>(clsId.toLong())
        val wordIdMap  = mutableListOf<Int?>(null)     // null = special token

        outer@ for ((wordIdx, word) in words.withIndex()) {
            val pieces = wordPiece(word.lowercase())
            for (piece in pieces) {
                if (tokenIds.size >= maxLength - 1) break@outer   // keep a slot for [SEP]
                tokenIds.add((vocab[piece] ?: unkId).toLong())
                wordIdMap.add(wordIdx)
            }
        }

        tokenIds.add(sepId.toLong())
        wordIdMap.add(null)

        // Allocate fixed-length output arrays
        val inputIds      = LongArray(maxLength) { padId.toLong() }
        val attentionMask = LongArray(maxLength) { 0L }
        val tokenTypeIds  = LongArray(maxLength) { 0L }
        val wordIds       = arrayOfNulls<Int>(maxLength)

        for (i in tokenIds.indices) {
            inputIds[i]      = tokenIds[i]
            attentionMask[i] = 1L
            wordIds[i]       = wordIdMap[i]
        }

        return TokenizerOutput(
            inputIds      = inputIds,
            attentionMask = attentionMask,
            tokenTypeIds  = tokenTypeIds,
            wordIds       = wordIds.toList(),
            words         = words,
        )
    }

    /**
     * WordPiece sub-word tokenization for a single (already lowercased) word.
     *
     * Returns vocabulary tokens including `##` prefixes for non-initial
     * pieces.  Returns `["[UNK]"]` if any sub-string cannot be matched.
     */
    private fun wordPiece(word: String): List<String> {
        if (word.isEmpty()) return emptyList()
        if (word in vocab) return listOf(word)

        val pieces = mutableListOf<String>()
        var start = 0

        while (start < word.length) {
            var end = word.length
            var found: String? = null

            while (start < end) {
                val sub      = word.substring(start, end)
                val candidate = if (start == 0) sub else "##$sub"
                if (candidate in vocab) {
                    found = candidate
                    break
                }
                end--
            }

            if (found == null) return listOf("[UNK]")
            pieces.add(found)
            start = end
        }

        return pieces
    }
}

/**
 * Fixed-length output from [WordPieceTokenizer.tokenize].
 *
 * All four arrays have exactly [maxLength] entries.  Pass [inputIds],
 * [attentionMask], and [tokenTypeIds] directly to the ONNX session;
 * use [wordIds] and [words] to map token-level predictions back to
 * the original whitespace-split words.
 */
data class TokenizerOutput(
    val inputIds:      LongArray,
    val attentionMask: LongArray,
    val tokenTypeIds:  LongArray,
    /** The word (0-based index into [words]) each token came from, or
     *  null for [CLS], [SEP], and [PAD] tokens. */
    val wordIds:       List<Int?>,
    /** Whitespace-split words from the original input text. */
    val words:         List<String>,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TokenizerOutput) return false
        return inputIds.contentEquals(other.inputIds) &&
            attentionMask.contentEquals(other.attentionMask) &&
            tokenTypeIds.contentEquals(other.tokenTypeIds) &&
            wordIds == other.wordIds &&
            words == other.words
    }

    override fun hashCode(): Int {
        var result = inputIds.contentHashCode()
        result = 31 * result + attentionMask.contentHashCode()
        result = 31 * result + tokenTypeIds.contentHashCode()
        result = 31 * result + wordIds.hashCode()
        result = 31 * result + words.hashCode()
        return result
    }
}
