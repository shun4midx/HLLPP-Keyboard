# Third-Party Licenses

## HLLPP
Code under `app/src/main/HyperLogLogPlusPlus-Autocorrect` incorporates code from `hllpp_cpp` from Shun's [`HyperLogLogPlusPlus-Autocorrect`](https://github.com/shun4midx/HyperLogLogPlusPlus-Autocorrect), also known as HLLPP, project.

The HLLPP project is distributed under the Apache License, Version 2.0.

A copy of the license is available at: [`app/src/main/HyperLogLogPlusPlus-Autocorrect/LICENSE`](app/src/main/HyperLogLogPlusPlus-Autocorrect/LICENSE)

## `tobopomo.js`

`app/src/main/assets/tsi_custom.json` is derived from `data/tsi.json` from the [`dylandy/tobopomo.js`](https://github.com/dylandy/tobopomo.js) project.

The upstream project is distributed under the GNU Lesser General Public License version 3.0 (LGPL-3.0).

`tsi_custom.json` contains modifications and additions made for HLLPP-Keyboard. This derived file is distributed under the GNU Lesser General Public License version 3.0.

A copy of the LGPL-3.0 license is available at: [`licenses/LGPL-3.0.md`](licenses/LGPL-3.0.md)

## `rime-cantonese`

[`jyut6ping3.chars_grouped.dict.json`](https://github.com/ducky4life/chinese-input-json/blob/main/output/jyut6ping3.chars_grouped.dict.json) is parsed from [char.csv](https://github.com/CanCLID/rime-cantonese-upstream/blob/main/char.csv) from the [`CanCLID/rime-cantonese-upstream`](https://github.com/CanCLID/rime-cantonese-upstream) project by [CanCLID](https://github.com/CanCLID).

The script used to parse the character data can be found at [`app/src/main/data/extract_jyutping_chars.py`](app/src/main/data/extract_jyutping_chars.py), which is modified from [`fetch_upstream.py`](https://github.com/rime/rime-cantonese/blob/main/scripts/fetch_upstream.py) in the [`rime/rime-cantonese`](https://github.com/rime/rime-cantonese) project by [rime](https://github.com/rime).

[`jyut6ping3.words.dict.json`](https://github.com/ducky4life/chinese-input-json/blob/main/output/jyut6ping3.words.dict.json1) is parsed from [jyut6ping3.words.dict.yaml](https://github.com/rime/rime-cantonese/blob/main/jyut6ping3.words.dict.yaml) from the [`rime/rime-cantonese`](https://github.com/rime/rime-cantonese) project by [rime](https://github.com/rime). Words which are not present in [`app/src/main/assets/canto_word_freq.json`](app/src/main/assets/canto_word_freq.json) are removed.

The script used to parse the word data can be found at [`app/src/main/data/extract_jyutping_words.py`](app/src/main/data/extract_jyutping_words.py).

`jyut6ping3.chars_grouped.dict.json` and `jyut6ping3.words.dict.json` are finally combined into [`app/src/main/assets/jyutping_grouped.json`](app/src/main/assets/jyutping_grouped.json). The script used to combine them can be found at [`app/src/main/data/combine_jyutping_all.py`](app/src/main/data/combine_jyutping_all.py).

`rime-cantonese` and `rime-cantonese-upstream` are licensed under the [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) License.

## `rime-cangjie`

[`app/src/main/assets/cangjie_grouped.json`](app/src/main/assets/cangjie_grouped.json) is parsed from [`cangjie5.base.dict.yaml`](https://github.com/rime/rime-cangjie/blob/master/cangjie5.base.dict.yaml) from the [`rime/rime-cangjie`](https://github.com/rime/rime-cangjie) project by [rime](https://github.com/rime).

The upstream project is distributed under the GNU Lesser General Public License version 3.0 (LGPL-3.0).

`cangjie_grouped.json` modifies `cangjie5.base.dict.yaml` to be in json format for usage in the HLLPP keyboard. Words with multiple cangjie inputs are grouped together in the json file. This derived file is distributed under the GNU Lesser General Public License version 3.0.

The script used to parse the yaml file can be found at [`app/src/main/data/extract_cangjie_chars.py`](app/src/main/data/extract_cangjie_chars.py).

A copy of the LGPL-3.0 license is available at: [`licenses/LGPL-3.0.md`](licenses/LGPL-3.0.md)

## `words.hk`

`app/src/main/assets/canto_word_freq.json` contains cantonese words and vocabulary sorted by frequency and is modified from the public domain word frequency list [`語料庫x詞表使用頻率 word frequency list`](https://words.hk/faiman/analysis/existingwordcount/) by [words.hk](https://words.hk/faiman/analysis/).

Except where otherwise noted, the original source code and other original components of HLLPP-Keyboard are distributed under the MIT License.
