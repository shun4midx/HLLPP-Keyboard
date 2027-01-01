import json

chars_file = "../output/jyut6ping3.chars_grouped.dict.json"
words_file = "../output/jyut6ping3.words.dict.json"
output_file = "../output/jyutping_grouped.json"

all_chars: dict[str, list[str]] = {}
all_words: dict[str, list[str]] = {}

with open(chars_file, 'r', encoding='utf-8') as c:
    all_chars = json.load(c)

with open(words_file, 'r', encoding='utf-8') as w:
    all_words = json.load(w)

with open(output_file, 'w', encoding='utf-8') as o:
    print("{", file=o, end="")
    for ch in all_chars:
        line = f'"{ch}": {json.dumps(all_chars[ch], ensure_ascii=False)},'
        print(line, file=o, end="")

    for word in all_words:
        line = f'"{word}": {json.dumps(all_words[word], ensure_ascii=False)},'
        print(line, file=o, end="")
    print("}", file=o, end="")