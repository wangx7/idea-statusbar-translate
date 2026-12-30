package com.wangx.statusbartranslate;

import com.intellij.openapi.application.ApplicationManager;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 1:1 port of VS Code extension "翻译(英汉词典)" (codeinchinese.englishchinesedictionary).
 */
public final class DictionaryService {

    public static final class TranslationResult {
        public final String query;
        public final String statusText;
        public final String tooltipHtml;
        public final String detailText;

        public TranslationResult(String query, String statusText, String tooltipHtml, String detailText) {
            this.query = query;
            this.statusText = statusText;
            this.tooltipHtml = tooltipHtml;
            this.detailText = detailText;
        }
    }

    private static final class WordForm {
        final String type;
        final String value;
        final List<String> protoForms;

        WordForm(String type, String value, List<String> protoForms) {
            this.type = type;
            this.value = value;
            this.protoForms = protoForms;
        }

        String displayValue() {
            if (protoForms != null) {
                return String.join(",", protoForms);
            }
            return value;
        }
    }

    private static final class WordEntry {
        final String word;
        final String meaning;
        final List<WordForm> forms;

        WordEntry(String word, String meaning, List<WordForm> forms) {
            this.word = word;
            this.meaning = meaning;
            this.forms = forms;
        }
    }

    private static final String POS_COMPUTER = "[计]";
    private static final String POS_NOUN = "n.";
    private static final String POS_ADJ = "a.";
    private static final String FORM_PROTO_TRANS = "原型变换形式";

    private static final Map<String, String> FORM_TYPES = new HashMap<>();
    private static final Map<String, String> COMMON_NAMES = new HashMap<>();
    private static final Map<String, String> COMMON_PHRASES = new HashMap<>();
    private static final Set<String> DO_NOT_TRANSLATE = new HashSet<>(Arrays.asList("to", "of", "bean"));
    private static final Set<String> POS_SET = new HashSet<>(Arrays.asList(
            "[j]", "[pl.]", "[专利]", "[临床]", "[主澳大利亚俚语]", "[主美国口语]",
            "[主美国新英格兰和中南部方言]", "[主美用英语]", "[主苏格兰英语]", "[主英国英语]",
            "[五金]", "[交]", "[交][水产]", "[人工智能]", "[人类]", "[会计]", "[作物]",
            "[俚语]", "[光]", "[免疫]", "[公路]", "[兽]", "[内科]", "[军]", "[军][化工]",
            "[军][核]", "[军][船]", "[农学]", "[农经]", "[冶]", "[分化]", "[制冷]", "[前缀]",
            "[加勒比英语]", "[加拿大英语]", "[动]", "[动][心理]", "[动力]", "[劳经]", "[化]",
            "[化学]", "[化工]", "[化工][电子]", "[医]", "[单复同]", "[印刷]", "[印度]", "[口语]",
            "[古生]", "[古语]", "[古语、书面语]", "[史]", "[园艺]", "[图情]", "[土壤]", "[地]",
            "[地物]", "[地理]", "[地理][水文]", "[地质]", "[地质][冶]", "[域]", "[声]", "[复]",
            "[复]n.[用作单]", "[复]n.[用作单或复]", "[复]n.[语]", "[复数]", "[复数，用作单数或复数]",
            "[天]", "[天物]", "[妇产]", "[宗]", "[家具]", "[岩]", "[工经]", "[希]", "[废语]",
            "[建]", "[律]", "[微]", "[德]", "[意]", "[拉]", "[拉][用于祈使语气]", "[拉丁语]",
            "[数]", "[数][光]", "[数][天]", "[无化]", "[无脊椎]", "[日语]", "[旧语]", "[昆]",
            "[有化]", "[服装]", "[木]", "[机]", "[材]", "[林]", "[树脂]", "[核]", "[植]",
            "[植保]", "[植物]", "[橡胶]", "[气象]", "[气象][物]", "[水产][无脊椎]", "[水利]",
            "[水文][地理]", "[水运]", "[水运][船]", "[油气]", "[泌尿]", "[法]", "[法语]", "[流]",
            "[测]", "[海洋]", "[涂料]", "[澳大利亚俚语]", "[澳大利亚口语]", "[激光]", "[炉窑]",
            "[牌]", "[物]", "[环境]", "[玻璃]", "[瑞士]", "[生]", "[生化]", "[生态]", "[生物]",
            "[生物物理]", "[生理]", "[用于祈使语气]", "[电]", "[电子]", "[电影]", "[电视]", "[电讯]",
            "[畜牧]", "[病毒]", "[皮革]", "[矿业]", "[矿物]", "[禽]", "[税收]", "[粗俗语]",
            "[粮食]", "[纺]", "[纺织业]", "[组织]", "[细胞]", "[经]", "[经管]", "[统计]", "[缩]",
            "[网络]", "[罕]", "[美]", "[美俗]", "[美口]", "[美国、加拿大口语]", "[美国中南部和南部方言]",
            "[美国俚语]", "[美国口语]", "[美国方言]", "[美国英语]", "[肿瘤]", "[胚]", "[能源]",
            "[脊椎]", "[自]", "[航]", "[航][安全]", "[航空]", "[船]", "[苏]",
            "[苏格兰和英格兰北部英语]", "[苏格兰英语]", "[英]", "[英国俚语]", "[英国口语]",
            "[英国方言]", "[英国英语]", "[英方]", "[药]", "[西]", "[解剖]",
            POS_COMPUTER, "[计][印刷]", "[计][图情]", "[计][心理]", "[计][统计]", "[计][语]",
            "[计][通信]", "[计划]", "[计量]", "[诗]", "[语]", "[财政]", "[贬义]", "[贸易]",
            "[贸易][税收]", "[车辆]", "[通信]", "[遗]", "[遗][免疫]", "[邮]", "[金融]", "[铁路]",
            "[食品]", "[鱼]", "[鸟]",
            POS_ADJ, "abbr.", "adj.", "adv.", "art.", "aux.", "col.", "comb.", "conj.",
            "exclam.", "ind.", "ing.", "int.", "interj.", POS_NOUN, "na.", "num.", "pers.",
            "ph.", "phr.", "pl.", "pla.", "pn.", "pp.", "pr.", "pref.", "prep.", "pron.",
            "quant.", "st.", "stuff.", "suf.", "suff.", "un.", "v.", "vbl.", "vi.", "vt."
    ));

    static {
        FORM_TYPES.put("p", "过去式");
        FORM_TYPES.put("d", "过去分词");
        FORM_TYPES.put("i", "现在分词");
        FORM_TYPES.put("3", "第三人称单数");
        FORM_TYPES.put("r", "形容词比较级");
        FORM_TYPES.put("t", "形容词最高级");
        FORM_TYPES.put("s", "名词复数形式");
        FORM_TYPES.put("0", "原型");
        FORM_TYPES.put("1", FORM_PROTO_TRANS);

        COMMON_NAMES.put("text", "文本");
        COMMON_NAMES.put("get", "获取");
        COMMON_NAMES.put("util", "功用");
        COMMON_NAMES.put("hash", "哈希");
        COMMON_NAMES.put("set", "置");
        COMMON_NAMES.put("is", "为");
        COMMON_NAMES.put("exception", "例外");
        COMMON_NAMES.put("key", "键");
        COMMON_NAMES.put("type", "类型");
        COMMON_NAMES.put("name", "名称");
        COMMON_NAMES.put("listener", "监听器");
        COMMON_NAMES.put("class", "类");
        COMMON_NAMES.put("method", "方法");
        COMMON_NAMES.put("time", "时间");
        COMMON_NAMES.put("event", "事件");
        COMMON_NAMES.put("file", "文件");
        COMMON_NAMES.put("new", "新");
        COMMON_NAMES.put("add", "添加");
        COMMON_NAMES.put("stream", "流");
        COMMON_NAMES.put("default", "默认");
        COMMON_NAMES.put("count", "计数");
        COMMON_NAMES.put("focus", "聚焦");
        COMMON_NAMES.put("value", "值");
        COMMON_NAMES.put("input", "输入");
        COMMON_NAMES.put("date", "日期");
        COMMON_NAMES.put("long", "长整型");
        COMMON_NAMES.put("size", "大小");
        COMMON_NAMES.put("thread", "线程");
        COMMON_NAMES.put("path", "路径");
        COMMON_NAMES.put("parameter", "参数");
        COMMON_NAMES.put("remove", "删除");

        COMMON_PHRASES.put("get started", "启动");
    }

    private static final Pattern ALPHA_RUN = Pattern.compile("[a-zA-Z]+");
    private static final Pattern CAMEL_TOKEN = Pattern.compile("[A-Z]+(?=[A-Z][a-z]|\\b)|[A-Z]?[a-z]+");
    private static final Pattern EN_PARENS = Pattern.compile(" *\\([^)]*\\) *");
    private static final Pattern BRACKETS = Pattern.compile(" *\\[[^\\]]*\\] *");

    private volatile Map<String, String> dictionary = null;
    private volatile Map<String, String> exchanges = null;
    private volatile boolean loading = false;

    public static DictionaryService getInstance() {
        return ApplicationManager.getApplication().getService(DictionaryService.class);
    }

    public void ensureLoadedAsync(Runnable onLoaded) {
        if (dictionary != null) {
            if (onLoaded != null) {
                onLoaded.run();
            }
            return;
        }
        synchronized (this) {
            if (dictionary != null) {
                if (onLoaded != null) {
                    onLoaded.run();
                }
                return;
            }
            if (loading) {
                return;
            }
            loading = true;
        }
        ApplicationManager.getApplication().executeOnPooledThread(() -> {
            Map<String, String> loadedDict = loadTsv("/dictionary/vscode_ecdict.tsv", 800_000);
            Map<String, String> loadedEx = loadTsv("/dictionary/vscode_exchange.tsv", 100_000);
            exchanges = loadedEx;
            dictionary = loadedDict;
            loading = false;
            if (onLoaded != null) {
                onLoaded.run();
            }
        });
    }

    private Map<String, String> loadTsv(String resourcePath, int initialCap) {
        Map<String, String> map = new HashMap<>(initialCap);
        try (InputStream is = DictionaryService.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                return Collections.emptyMap();
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8), 65536)) {
                String line;
                while ((line = reader.readLine()) != null) {
                    int tab = line.indexOf('\t');
                    if (tab > 0 && tab < line.length() - 1) {
                        String key = line.substring(0, tab);
                        String val = line.substring(tab + 1);
                        map.put(key, val);
                    }
                }
            }
        } catch (Exception ignored) {
            return Collections.emptyMap();
        }
        return map;
    }

    public TranslationResult translate(String rawSelection) {
        if (rawSelection == null) {
            return null;
        }
        String trimmed = rawSelection.trim();
        if (trimmed.isEmpty() || trimmed.length() > 120) {
            return null;
        }

        Map<String, String> dict = dictionary;
        Map<String, String> ex = exchanges;
        if (dict == null || ex == null) {
            return new TranslationResult(trimmed, "词典加载中...", "词典正在后台加载，请稍候...", "词典正在后台加载，请稍候...");
        }

        // First: if user selected a spaced phrase directly present in dictionary or common phrases
        if (trimmed.contains(" ")) {
            String normalizedSpace = trimmed.replaceAll("\\s+", " ");
            String lowerPhrase = normalizedSpace.toLowerCase(Locale.ROOT);
            String phraseMeaning = COMMON_PHRASES.get(lowerPhrase);
            if (phraseMeaning == null) {
                phraseMeaning = dict.get(normalizedSpace);
            }
            if (phraseMeaning == null) {
                phraseMeaning = dict.get(lowerPhrase);
            }
            if (phraseMeaning != null) {
                String brief = phraseMeaning.replace("\\n", " ");
                String status = truncate(brief, 45);
                String detail = "【" + normalizedSpace + "】 " + brief;
                String html = "<html><b>【" + escapeHtml(normalizedSpace) + "】</b><br>"
                        + escapeHtml(phraseMeaning.replace("\\n", "\n")).replace("\n", "<br>") + "</html>";
                return new TranslationResult(normalizedSpace, status, html, detail);
            }
        }

        // Extract words (identical to VS Code extension 取字段中所有词, plus fallback for spaced words)
        List<String> allWords = extractWords(trimmed);
        if (allWords.isEmpty()) {
            return null;
        }

        List<WordEntry> entries = new ArrayList<>(allWords.size());
        for (String word : allWords) {
            String processed = word;
            if (!processed.equals(word.toUpperCase(Locale.ROOT))) {
                processed = word.toLowerCase(Locale.ROOT);
            } else {
                // Uppercase constant (e.g. SHIPMENT): check exact uppercase first, else lowercase
                if (!dict.containsKey(processed)) {
                    processed = word.toLowerCase(Locale.ROOT);
                }
            }

            if (DO_NOT_TRANSLATE.contains(processed)) {
                entries.add(new WordEntry(processed, processed, Collections.emptyList()));
                continue;
            }

            // Only lemmatize when identifier contains multiple words (exact VS Code behavior)
            if (allWords.size() > 1) {
                processed = getPrototype(processed, extractForms(ex.get(processed)));
            }
            List<WordForm> forms = extractForms(ex.get(processed));
            entries.add(new WordEntry(processed, dict.get(processed), forms));
        }

        String meaning;
        if (entries.size() > 1) {
            String phraseMeaning = lookupPhrase(entries, dict);
            if (phraseMeaning != null) {
                meaning = phraseMeaning;
            } else {
                meaning = translateWordByWord(trimmed, entries, allWords);
            }
        } else {
            meaning = entries.get(0).meaning;
        }

        // Status bar text (mirrors 显示简要信息 + 显示词条)
        String statusBrief;
        if (meaning == null || meaning.isEmpty()) {
            statusBrief = "查无结果: " + trimmed;
        } else if (entries.size() == 1) {
            statusBrief = formatSingleWordEntry(entries.get(0), false, true);
        } else {
            statusBrief = meaning;
        }

        // Full detail & HTML tooltip (mirrors 显示字段信息)
        String detailText;
        String tooltipHtml;
        if (entries.size() == 1) {
            WordEntry e = entries.get(0);
            detailText = formatSingleWordEntry(e, true, true);
            StringBuilder html = new StringBuilder("<html><b>【").append(escapeHtml(e.word)).append("】</b>");
            if (e.meaning != null) {
                html.append("<br>").append(escapeHtml(e.meaning.replace("\\n", "\n")).replace("\n", "<br>"));
            } else {
                html.append("<br>查无结果");
            }
            if (!e.forms.isEmpty()) {
                html.append("<br><br>");
                for (WordForm f : e.forms) {
                    html.append(escapeHtml(f.type)).append(": ").append(escapeHtml(f.displayValue())).append("; ");
                }
            }
            html.append("</html>");
            tooltipHtml = html.toString();
        } else {
            StringBuilder detailSb = new StringBuilder();
            StringBuilder htmlSb = new StringBuilder("<html>");
            if (meaning != null && !meaning.isEmpty()) {
                detailSb.append(trimmed).append(" => ").append(meaning).append("\n");
                htmlSb.append("<b>").append(escapeHtml(trimmed)).append("</b>: ")
                        .append(escapeHtml(meaning)).append("<br><br>");
            }
            for (int i = 0; i < entries.size(); i++) {
                WordEntry e = entries.get(i);
                String line = formatSingleWordEntry(e, true, false);
                if (i > 0) {
                    detailSb.append("\n");
                    htmlSb.append("<br>");
                }
                detailSb.append(line);
                htmlSb.append("<b>【").append(escapeHtml(e.word)).append("】</b> ");
                htmlSb.append(e.meaning != null ? escapeHtml(e.meaning.replace("\\n", " ")) : "未收录");
            }
            htmlSb.append("</html>");
            detailText = detailSb.toString();
            tooltipHtml = htmlSb.toString();
        }

        // VS Code shows up to 30-45 chars in status bar; 42 chars fits IDEA status bar nicely
        return new TranslationResult(trimmed, truncate(statusBrief.trim(), 42), tooltipHtml, detailText);
    }

    private static String formatSingleWordEntry(WordEntry entry, boolean showWord, boolean showForms) {
        StringBuilder sb = new StringBuilder();
        if (showWord) {
            sb.append("【").append(entry.word).append("】");
        }
        if (entry.meaning != null && !entry.meaning.isEmpty()) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(entry.meaning.replace("\\n", " "));
        }
        if (showForms && !entry.forms.isEmpty()) {
            sb.append("  ");
            for (WordForm f : entry.forms) {
                sb.append(f.type).append(": ").append(f.displayValue()).append("; ");
            }
        }
        return sb.toString().trim();
    }

    private static List<String> extractWords(String text) {
        List<String> result = new ArrayList<>();
        Matcher alpha = ALPHA_RUN.matcher(text);
        while (alpha.find()) {
            String run = alpha.group();
            Matcher camel = CAMEL_TOKEN.matcher(run);
            while (camel.find()) {
                String tok = camel.group();
                if (!tok.isEmpty()) {
                    result.add(tok);
                }
            }
        }
        return result;
    }

    private static List<WordForm> extractForms(String raw) {
        if (raw == null || raw.isEmpty()) {
            return Collections.emptyList();
        }
        List<WordForm> list = new ArrayList<>();
        for (String field : raw.split("/")) {
            int colon = field.indexOf(':');
            if (colon <= 0) continue;
            String code = field.substring(0, colon);
            String val = field.substring(colon + 1);
            String type = FORM_TYPES.getOrDefault(code, code);
            if (FORM_PROTO_TRANS.equals(type)) {
                List<String> protoForms = new ArrayList<>();
                for (int i = 0; i < val.length(); i++) {
                    String c = String.valueOf(val.charAt(i));
                    protoForms.add(FORM_TYPES.getOrDefault(c, c));
                }
                list.add(new WordForm(type, val, protoForms));
            } else {
                list.add(new WordForm(type, val, null));
            }
        }
        return list;
    }

    private static String getPrototype(String word, List<WordForm> forms) {
        if (forms == null || forms.isEmpty()) {
            return word;
        }
        String proto = word;
        boolean shouldUseProto = false;
        for (WordForm f : forms) {
            if (FORM_PROTO_TRANS.equals(f.type) && f.protoForms != null
                    && (f.protoForms.contains("名词复数形式") || f.protoForms.contains("现在分词"))) {
                shouldUseProto = true;
            }
            if ("原型".equals(f.type) && !f.value.isEmpty()) {
                proto = f.value;
            }
        }
        return shouldUseProto ? proto : word;
    }

    private static String lookupPhrase(List<WordEntry> entries, Map<String, String> dict) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(entries.get(i).word);
        }
        String phrase = sb.toString();
        String custom = COMMON_PHRASES.get(phrase);
        if (custom != null) {
            return custom;
        }
        String dictVal = dict.get(phrase);
        return dictVal != null ? pickPreferred(dictVal, POS_COMPUTER) : null;
    }

    private static String translateWordByWord(String raw, List<WordEntry> entries, List<String> allWords) {
        String remaining = raw;
        List<String> chosen = selectMeanings(entries, allWords);
        List<String> parts = new ArrayList<>();

        for (int i = 0; i < allWords.size(); i++) {
            String nextWord = allWords.get(i);
            int idx = remaining.indexOf(nextWord);
            if (idx > 0) {
                parts.add(remaining.substring(0, idx));
            }
            String custom = COMMON_NAMES.get(entries.get(i).word);
            parts.add(custom != null ? custom : chosen.get(i));
            if (idx >= 0) {
                remaining = remaining.substring(idx + nextWord.length());
            }
        }
        if (!remaining.isEmpty()) {
            parts.add(remaining);
        }
        if (parts.size() > 1 && parts.get(0).indexOf("...") > 0) {
            StringBuilder rest = new StringBuilder();
            for (int i = 1; i < parts.size(); i++) {
                rest.append(parts.get(i));
            }
            return parts.get(0).replace("...", rest.toString());
        }
        return String.join("", parts);
    }

    private static List<String> selectMeanings(List<WordEntry> entries, List<String> allWords) {
        List<String> result = new ArrayList<>(entries.size());
        if (entries.size() == 2) {
            String m1 = entries.get(0).meaning;
            String m2 = entries.get(1).meaning;
            if (m1 != null && parseByPos(m1).containsKey(POS_ADJ)
                    && m2 != null && parseByPos(m2).containsKey(POS_NOUN)) {
                result.add(pickPreferred(m1, POS_ADJ));
                result.add(pickPreferred(m2, POS_NOUN));
                return result;
            }
        }
        for (int i = 0; i < entries.size(); i++) {
            WordEntry e = entries.get(i);
            result.add(e.meaning != null ? pickPreferred(e.meaning, POS_COMPUTER) : allWords.get(i));
        }
        return result;
    }

    private static Map<String, List<String>> parseByPos(String cnMeaning) {
        Map<String, List<String>> posMap = new LinkedHashMap<>();
        String[] lines = cnMeaning.split("\\\\n");
        for (String line : lines) {
            String rest = line;
            int space = rest.indexOf(' ');
            String pos = space > 0 ? rest.substring(0, space) : "";
            if (!pos.isEmpty() && POS_SET.contains(pos)) {
                rest = rest.substring(pos.length()).trim();
            } else {
                pos = "";
            }
            String[] items = rest.split("[；;,]");
            List<String> meanings = new ArrayList<>(items.length);
            for (String item : items) {
                meanings.add(item.trim());
            }
            posMap.put(pos, meanings);
        }
        return posMap;
    }

    private static String pickPreferred(String cnMeaning, String preferredPos) {
        if (cnMeaning == null || cnMeaning.isEmpty()) {
            return "";
        }
        Map<String, List<String>> posMap = parseByPos(cnMeaning);
        String chosen = "";
        if (posMap.containsKey(POS_COMPUTER)) {
            chosen = posMap.get(POS_COMPUTER).get(0);
        } else if (posMap.containsKey(preferredPos)) {
            chosen = posMap.get(preferredPos).get(0);
        } else {
            for (List<String> vals : posMap.values()) {
                if (!vals.isEmpty()) {
                    chosen = vals.get(0);
                    break;
                }
            }
        }
        return stripParens(chosen);
    }

    private static String stripParens(String s) {
        String res = stripPair(s, '（', '）');
        res = EN_PARENS.matcher(res).replaceAll("");
        res = BRACKETS.matcher(res).replaceAll("");
        return res.trim();
    }

    private static String stripPair(String s, char open, char close) {
        int a = s.indexOf(open);
        int b = s.indexOf(close);
        if (a == -1 || b == -1 || b < a) {
            return s;
        }
        return s.substring(0, a) + s.substring(b + 1);
    }

    private static String truncate(String s, int maxLen) {
        if (s.length() <= maxLen) return s;
        return s.substring(0, maxLen - 1) + "...";
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
