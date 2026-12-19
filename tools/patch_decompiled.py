#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
修复 CFR 反编译产物中的编译错误，把 src_raw/ 转成可编译的 src/。
仅做一次性的语义等价修复，不改变任何运行期行为。
"""
import io
import os
import re
import sys

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def read(p):
    with io.open(p, "r", encoding="utf-8") as f:
        return f.read()


def write(p, s):
    with io.open(p, "w", encoding="utf-8", newline="\n") as f:
        f.write(s)


def patch_core(src):
    s = read(os.path.join(src, "LiuYaoCore.java"))

    # 1) 枚举 switch 的 case 标签必须是非限定名
    s = re.sub(r"case DayOfWeek\.", "case ", s)
    # 2) 全枚举 switch 表达式不能带 default（原字节码是编译器生成的 ICCE 分支）
    s = re.sub(r"(?m)^\s*default -> throw new IncompatibleClassChangeError\(\);\r?\n", "", s)
    # 3) 反编译器把 boolean 局部变量声明丢了
    s = s.replace(
        "                n = this.pillars.isXunKong(naJia.branchIndex);",
        "                boolean kong = this.pillars.isXunKong(naJia.branchIndex);",
    )
    s = s.replace("naJia, n != 0, bl5", "naJia, kong, bl5")
    write(os.path.join(src, "LiuYaoCore.java"), s)


PARSE_CAST_NEW = '''    static int[] parseCast(String string) {
        String string2 = string.trim();
        ArrayList<Integer> arrayList = new ArrayList<Integer>();
        if (string2.contains(",") || string2.contains(" ") || string2.contains("-")) {
            for (String string3 : string2.split("[,\\uff0c\\\\s-]+")) {
                if (string3.isBlank()) continue;
                arrayList.add(Integer.parseInt(string3.trim()));
            }
        } else {
            for (int i = 0; i < string2.length(); ++i) {
                char c = string2.charAt(i);
                if (!Character.isDigit(c)) continue;
                arrayList.add(c - 48);
            }
        }
        if (arrayList.size() != 6) {
            throw new IllegalArgumentException("--cast 需要 6 个爻值（初爻到上爻）: " + string);
        }
        int[] objectArray = new int[6];
        for (int i = 0; i < 6; ++i) {
            int n = (Integer)arrayList.get(i);
            if (n < 6 || n > 9) {
                throw new IllegalArgumentException("爻值只能是 6/7/8/9: " + n);
            }
            objectArray[i] = n;
        }
        return objectArray;
    }'''


def patch_app(src):
    p = os.path.join(src, "LiuYaoApp.java")
    s = read(p)

    # 4) parseCast：反编译把 int[] / ArrayList 的局部变量类型搞乱了
    m = re.search(r"    static int\[\] parseCast\(String string\) \{.*?\n    \}", s, re.S)
    if not m:
        raise SystemExit("parseCast not found")
    s = s[: m.start()] + PARSE_CAST_NEW + s[m.end():]

    # 5) drawRows：同一个 slot 被两个不同类型的变量复用
    s = s.replace(
        "                int n5;\n                Object object;\n",
        "                int n5;\n",
    )
    s = s.replace(
        '                    object = row.yang ? "\\u25cb" : "\\u00d7";\n'
        "                    ChartPanel.textCenter(graphics2D, (String)object, n + 310, n7 + 7, ChartPanel.display(20.0f), CINNABAR);",
        '                    String string = row.yang ? "\\u25cb" : "\\u00d7";\n'
        "                    ChartPanel.textCenter(graphics2D, string, n + 310, n7 + 7, ChartPanel.display(20.0f), CINNABAR);",
    )
    # 真机上这些字符串是实汉字，两种写法都处理
    s = re.sub(
        r'object = row\.yang \? "(?:\\u25cb|○)" : "(?:\\u00d7|×)";\n(\s+)ChartPanel\.textCenter\(graphics2D, \(String\)object,',
        lambda m: 'String string = row.yang ? "\u25cb" : "\u00d7";\n'
        + m.group(1)
        + "ChartPanel.textCenter(graphics2D, string,",
        s,
    )
    s = s.replace(
        "                object = new ArrayList();\n                ArrayList<Color> arrayList = new ArrayList<Color>();",
        "                ArrayList<String> object = new ArrayList<String>();\n"
        "                ArrayList<Color> arrayList = new ArrayList<Color>();",
    )

    # 6) 匿名内部类里的 this.xxx 必须指向外部类实例
    anon_re = re.compile(r"new (MouseAdapter|FocusAdapter|ComponentAdapter|AbstractAction|WindowAdapter)\(\)\s*\{")
    class_re = re.compile(r"^\s*(?:static |final |public |private )*(?:static )?(?:final )?class\s+(\w+)")
    out = []
    depth = 0
    anon_depth = -1
    outer = "LiuYaoApp"
    fixed = 0
    for line in s.split("\n"):
        if class_re.match(line):
            outer = class_re.match(line).group(1)
        if anon_re.search(line):
            anon_depth = depth + line.count("{") - line.count("}")
        elif anon_depth >= 0 and depth < anon_depth:
            anon_depth = -1
        if anon_depth >= 0 and "this." in line:
            line = line.replace("this.", outer + ".this.")
            fixed += 1
        out.append(line)
        depth += line.count("{") - line.count("}")
    s = "\n".join(out)
    write(p, s)
    print("anonymous-class this refs fixed:", fixed)


if __name__ == "__main__":
    src = os.path.join(BASE, "src")
    patch_core(src)
    patch_app(src)
    print("patched ok")
