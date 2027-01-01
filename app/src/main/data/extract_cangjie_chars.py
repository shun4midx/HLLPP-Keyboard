import json

input_file = "../input/cangjie5.base.dict.yaml"
output_file = "../output/cangjie5.base.dict.json"

grouped_cangjie: dict[str, list[str]] = {}

with open(input_file, 'r', encoding='utf-8') as f:
    for line in f:
        extracted = line.split('\t')
        word = extracted[0]
        cangjie = extracted[1].removesuffix('\n')

        if not word in grouped_cangjie:
            grouped_cangjie[word] = []

        grouped_cangjie[word].append(cangjie)

with open(output_file, 'w', encoding='utf-8') as o:
    print("{", file=o, end="")
    for word in grouped_cangjie:
        line = f'"{word}": {json.dumps(grouped_cangjie[word])},'
        print(line, file=o, end="")
    print("}", file=o, end="")