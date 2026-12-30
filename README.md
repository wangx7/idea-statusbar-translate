# StatusBar Translate (英汉词典)

Offline English-Chinese dictionary plugin in the bottom status bar for IntelliJ IDEA & all JetBrains IDEs.

本插件直接移植自 VS Code 扩展 [EnglishChineseDictionary（翻译-英汉词典）](https://github.com/program-in-chinese/vscode_english_chinese_dictionary)，由 **wangx** 与 **Gemini Neon** 完成 JetBrains IDE 适配。

## Features

- **100% Offline**: Embedded 768K+ ECDICT dictionary entries and 96K+ word-form exchange records. No network, no API keys, no rate limits.
- **Status Bar Interaction**: Double-click or select any English word, `camelCase`, `PascalCase`, or `snake_case` identifier to see the Chinese translation directly in the bottom status bar. Automatically hides when nothing is selected.
- **Programmer-Optimized**: Prioritizes `[计]` (computer science) definitions, common programming identifiers, phrase matching, and word-form lemmatization.
- **Hover & Click for Details**: Hover or click the status bar item to inspect full definitions and word forms.

## Compatibility

- All JetBrains IDEs (IntelliJ IDEA, WebStorm, PyCharm, GoLand, CLion, Rider, DataGrip, Android Studio, etc.) version **2023.2+** (build `232` and above).

## License

MIT License. Dictionary data from [ECDICT](https://github.com/skywind3000/ECDICT).
