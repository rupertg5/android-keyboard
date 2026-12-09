"""Generate local Keyboard Lab Mandarin Zipf frequency asset from wordfreq."""
from pathlib import Path
from wordfreq import top_n_list, zipf_frequency

out = Path(__file__).resolve().parents[1] / "java/assets/learning/zh_frequency.tsv"
out.parent.mkdir(parents=True, exist_ok=True)
words = top_n_list("zh", 100000)
with out.open("w", encoding="utf-8", newline="\n") as f:
    for word in words:
        if any("\u3400" <= c <= "\u9fff" for c in word) and not any(c.isspace() for c in word):
            f.write(f"{word}\t{zipf_frequency(word, 'zh'):.3f}\n")
print(f"Generated {out} ({out.stat().st_size:,} bytes)")
