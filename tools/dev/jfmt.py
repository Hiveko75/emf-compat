"""Whitespace-only tidy of densely written Java: spaces round assignment and comparison operators,
after commas and keywords, before an opening brace; one statement to a line. Literals and comments
are left alone, and the result is checked to differ from the source in whitespace only."""
import re
import sys
from pathlib import Path

OPS = r">>>=|<<=|>>=|==|!=|<=|>=|&&|\|\||\+=|-=|\*=|/=|%=|&=|\|=|\^=|->|="


def quoted_end(src, start):
    quote = src[start]
    escaped = False
    for i in range(start + 1, len(src)):
        if escaped:
            escaped = False
        elif src[i] == "\\":
            escaped = True
        elif src[i] == quote:
            return i + 1
    return len(src)


def segments(src):
    """(is_code, text) pieces: code apart from string/char literals, text blocks and comments."""
    out, i, n, start = [], 0, len(src), 0
    while i < n:
        c = src[i]
        two = src[i:i + 2]
        if two == "//":
            j = src.find("\n", i)
            j = n if j < 0 else j
        elif two == "/*":
            j = src.find("*/", i + 2)
            j = n if j < 0 else j + 2
        elif src[i:i + 3] == '"""':
            j = src.find('"""', i + 3)
            j = n if j < 0 else j + 3
        elif c in ('"', "'"):
            j = quoted_end(src, i)
        else:
            i += 1
            continue
        if start < i:
            out.append((True, src[start:i]))
        out.append((False, src[i:j]))
        i = start = j
    if start < n:
        out.append((True, src[start:]))
    return out


NUM = re.compile(r"(?<![\w.])(?:\d[\w.]*|\.\d[\w]*)(?:(?<=[eE])[+-]\d\w*)?")


def generic_start(code, i):
    prefix = code[:i].rstrip()
    before = re.search(r"([A-Za-z_][\w]*)$", prefix)
    after = code[i + 1:i + 2]
    if not after or not (after.isalpha() or after in "?>"):
        return False
    if prefix.endswith("."):
        return True
    if before is None:
        return False
    name = before.group()
    return name[0].isupper() or name in ("static", "public", "private", "protected", "final")


def space_comparison(code, i, out):
    n, c = len(code), code[i]
    while out and out[-1] in " \t":
        out.pop()
    out.append(f" {c} ")
    i += 1
    while i < n and code[i] in " \t":
        i += 1
    return i


def angles(code):
    """Spaces round < and > where they compare; the brackets of a generic type are left alone."""
    out, open_generics, i, n = [], 0, 0, len(code)
    while i < n:
        c = code[i]
        if code[i:i + 3] == ">>>" or code[i:i + 2] in ("<<", ">>", "<=", ">=", "->"):
            width = 3 if code[i:i + 3] == ">>>" else 2
            out.append(code[i:i + width])
            i += width
            continue
        if c in "<>" and not (c == ">" and open_generics or c == "<" and generic_start(code, i)):
            i = space_comparison(code, i, out)
            continue
        if c == "<":
            open_generics += 1
        elif c == ">":
            open_generics -= 1
        elif c in ";{}":
            open_generics = 0
        out.append(c)
        i += 1
    return "".join(out)


def arithmetic(code):
    """Spaces round a binary + - * / %: after a name, a number or a closing bracket, never a sign."""
    kept = []

    def keep(m):
        kept.append(m.group(0))
        return f"\x00{len(kept) - 1}\x00"

    code = NUM.sub(keep, code)
    code = re.sub(r"(?<=[\w)\]\x00])[ \t]*(?<![+\-*/])([*/%]|\+(?![+=])|-(?![\-=>]))[ \t]*(?=[\w(.\x00!~+\-])",
                  lambda m: " " + m.group(1) + " ", code)
    code = re.sub(r"\bimport ([\w.]+) \* ;", r"import \1*;", code)
    code = re.sub(r"(\w)\. \* ;", r"\1.*;", code)
    code = re.sub(r"\b(return|case|throw|else|yield) ([+-]) (?=[\w(.\x00])", r"\1 \2", code)
    return re.sub(r"\x00(\d+)\x00", lambda m: kept[int(m.group(1))], code)


def tidy(code):
    code = re.sub(rf"(?<=\S)[ \t]*({OPS})[ \t]*(?=\S)", lambda m: " " + m.group(1) + " ", code)
    code = re.sub(rf"(?m)^([ \t]*)({OPS})[ \t]*(?=\S)", lambda m: m.group(1) + m.group(2) + " ", code)
    code = re.sub(r",(?=[^\s])", ", ", code)
    code = re.sub(r"\b(if|for|while|switch|catch|synchronized)\(", r"\1 (", code)
    code = re.sub(r"\)\{", ") {", code)
    code = re.sub(r"\)(?=[A-Za-z_])", ") ", code)
    code = re.sub(r"\b(else|try|finally|do)\{", r"\1 {", code)
    code = re.sub(r"\}(else|catch|finally|while)\b", r"} \1", code)
    code = re.sub(r";(?=[^\s})])", "; ", code)
    code = re.sub(r"(\)|\belse|\btry|\bfinally|->) \{[ \t]*([^{}\n]*;)[ \t]*\}", r"\1 { \2 }", code)
    return arithmetic(angles(code))


def colons(line_code):
    """Spaces round the colon of a ternary or a for-each, never a label's or a method reference's."""
    if re.match(r"\s*(case\b|default\b)", line_code):
        return line_code
    ternary = re.search(r"(?<![<,(\s])\s*\?(?!\s*[>,)])|[^<,\s(]\s+\?\s", line_code) is not None
    foreach = re.search(r"\bfor \([^;]*$|\bfor \([^;()]*\)", line_code) is not None
    if not (ternary or foreach):
        return line_code
    if ternary:
        line_code = re.sub(r"(?<=[^\s<,(])[ \t]*\?[ \t]*(?=[^\s>,)])", " ? ", line_code)
    return re.sub(r"(?<![:\s])[ \t]*:[ \t]*(?![:\s])", " : ", line_code)


ATOM = re.compile("\x01(\\d+)\x01")


def statement_cuts(line):
    depth = brace = 0
    cuts = []
    for k, ch in enumerate(line):
        if ch in "([":
            depth += 1
        elif ch in ")]":
            depth -= 1
        elif ch == "{":
            brace += 1
        elif ch == "}":
            brace -= 1
        elif ch == ";" and depth == 0 and brace == 0:
            cuts.append(k + 1)
    return cuts


def split_statements(line, kinds):
    """`a; b;` at statement level becomes two lines; a for header and an inline block stay whole."""
    indent = re.match(r"[ \t]*", line).group(0)
    cuts = statement_cuts(line)
    if not cuts:
        return [line]
    out, start = [], 0
    for cut in cuts:
        out.append(line[start:cut])
        start = cut
    rest = line[start:]
    m = ATOM.fullmatch(rest.strip())
    if rest.strip() and not (m and kinds[int(m.group(1))] == "comment"):
        out.append(rest)
    elif rest.strip():
        out[-1] += rest
    if len(out) < 2 or any(p.count("{") != p.count("}") for p in out):
        return [line]
    return [out[0].rstrip()] + [indent + p.strip() for p in out[1:]]


def squeeze(text):
    return "".join(t if not code else re.sub(r"\s+", "", t) for code, t in segments(text))


def fmt(src):
    pieces = segments(src)
    kept, kinds, text = [], [], []
    for code, t in pieces:
        if code:
            text.append(t)
        else:
            kept.append(t)
            kinds.append("comment" if t.startswith("/") else "literal")
            text.append(f"\x01{len(kept) - 1}\x01")
    body = tidy("".join(text))
    lines = []
    for line in body.split("\n"):
        lines += split_statements(colons(line), kinds)
    out = "\n".join(l.rstrip() if l.strip() else "" for l in lines)
    out = ATOM.sub(lambda m: kept[int(m.group(1))], out)
    if squeeze(out) != squeeze(src):
        raise ValueError("not a whitespace-only change")
    return out


def java_source(name):
    """Only edit regular Java sources within the invocation directory or this checkout."""
    path = Path(name)
    if path.suffix != ".java" or path.is_symlink():
        raise ValueError("expected a Java source file")
    path = path.resolve(strict=True)
    if not path.is_file() or path.suffix != ".java":
        raise ValueError("expected a regular Java file")
    if not (path.is_relative_to(Path.cwd()) or path.is_relative_to(Path(__file__).resolve().parents[2])):
        raise ValueError("path outside working directory and checkout")
    if path.stat().st_size > 8 * 1024 * 1024:
        raise ValueError("Java source exceeds 8 MiB")
    return path


def main(paths):
    changed = 0
    for name in paths:
        try:
            path = java_source(name)
            src = path.read_text(encoding="utf-8")
            out = fmt(src)
        except (ValueError, OSError) as e:
            print("SKIP", name, e)
            continue
        if out != src:
            path.write_text(out, encoding="utf-8")
            changed += 1
    print(changed, "files changed of", len(paths))


if __name__ == "__main__":
    main(sys.argv[1:])
