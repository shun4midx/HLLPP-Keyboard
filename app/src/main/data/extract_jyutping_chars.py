# modified from https://github.com/rime/rime-cantonese/blob/main/scripts/fetch_upstream.py

import sys
from datetime import datetime
from os.path import join
import json

input_dir = "../input"
input_file = "char.csv"
output_dir = "../output"

# header

try:
    upstream_dir = input_dir
except IndexError:
    print('Error: Please provide upstream directory as a command line argument.', file=sys.stderr)
    sys.exit(-1)

def sort_criteria(entry):
    char, jyutping, *rest = entry
    return len(char), jyutping, char, *rest

# char

chars_list = []

with open(join(upstream_dir, input_file), encoding='utf-8') as f:
    next(f)  # skip header

    for line in f:
        char, jyutping, pron_rank, tone_var, literary_vernacular, comment = line.rstrip('\n').split(',')
        if " " not in jyutping:
            chars_list.append((char, jyutping))

chars_list.sort(key=sort_criteria)


# HLLPP custom dictionary parsing

# chars: in "char": "jyutping" format

with open(output_dir + '/jyut6ping3.chars.dict.json', 'w', encoding='utf-8') as f:
    print("{", file=f, end="")
    for char, jyutping in chars_list:
        line = f'"{char}": "{jyutping}",'
        print(line, file=f, end="")
    print("}", file=f, end="")


# grouped: in "jyutping": [words] format

grouped_jyutping: dict[str, list[str]] = {}
for char, jyutping in chars_list:
    if not jyutping in grouped_jyutping:
        grouped_jyutping[jyutping] = []
    grouped_jyutping[jyutping].append(str(char))

with open(output_dir + '/jyut6ping3.chars_grouped.dict.json', 'w', encoding='utf-8') as f:
    print("{", file=f, end="")
    for jyutping in grouped_jyutping:
        words = grouped_jyutping[jyutping]
        line = f'"{jyutping}": {json.dumps(words, ensure_ascii=False)},'
        print(line, file=f, end="")
    print("}", file=f, end="")
