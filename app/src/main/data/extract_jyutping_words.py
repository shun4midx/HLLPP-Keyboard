import json

input_file = "../input/jyut6ping3.words.dict.yaml"
output_file = "../output/jyut6ping3.words.dict.json"
canto_words_file = "../input/canto_word_freq.json"

all_canto_words: set[str] = ()
with open(canto_words_file, 'r', encoding='utf-8') as f:
    all_canto_words = json.load(f)

grouped_jyutping: dict[str, list[str]] = {}

with open(input_file, 'r', encoding='utf-8') as f:
    for line in f:
        extracted = line.split('\t')
        vocab = extracted[0]
        jyutping = extracted[1].removesuffix('\n')

        if vocab in all_canto_words:
            if not jyutping in grouped_jyutping:
                grouped_jyutping[jyutping] = []

            grouped_jyutping[jyutping].append(vocab)

with open(output_file, 'w', encoding='utf-8') as o:
    print("{", file=o, end="")
    for jyutping in grouped_jyutping:
        line = f'"{jyutping}": {json.dumps(grouped_jyutping[jyutping], ensure_ascii=False)},'
        print(line, file=o, end="")
    print("}", file=o, end="")