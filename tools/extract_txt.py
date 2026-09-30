"""Extract TXT v1.1 (SmartExam) -> JSON v1.
Usage: python tools/extract_txt.py input.txt -o output.json
Chuẩn TXT xem txt_format.md. Output JSON khớp plan.md §6.2 + §6.4.
Chỉ dùng stdlib để demo local 0 cài đặt.
"""
import argparse
import json
import re
import sys

HEADER_RE = re.compile(r"\[(MCQ|TF)(?:\|D:([1-3]))?\]", re.IGNORECASE)
TOPIC_RE = re.compile(r"#TOPIC\s*:\s*(.+)", re.IGNORECASE)
FTAGS_RE = re.compile(r"#TAGS\s*:\s*(.+)", re.IGNORECASE)

KEY_RE = re.compile(r"^([A-Za-z_]+)\s*[:.]\s*(.*)$")

VALID_KEYS = {
    "Q", "A", "B", "C", "D", "a", "b", "c", "d",
    "ANS", "TAGS", "HINT", "ANALYSIS", "REASONING", "SOLUTION",
    "EXPLAIN_A", "EXPLAIN_B", "EXPLAIN_C", "EXPLAIN_D",
    "EXPLAIN_a", "EXPLAIN_b", "EXPLAIN_c", "EXPLAIN_d",
}


def norm_tags(s):
    if not s:
        return []
    return sorted({t.strip().lower() for t in s.split(",") if t.strip()})


def norm_tf_token(tok):
    t = tok.strip().upper()
    if t in ("D", "T", "TRUE", "ĐÚNG", "Đ"):
        return True
    if t in ("S", "F", "FALSE", "SAI"):
        return False
    return None


def parse_file(text):
    lines = text.splitlines()
    cur_topic = None
    cur_ftags = []
    blocks = []
    cur = []
    in_block = False
    # gom block: từ header [...] đến ---
    for ln in lines:
        s = ln.strip()
        m = TOPIC_RE.match(s)
        if m:
            cur_topic = m.group(1).strip()
            continue
        m = FTAGS_RE.match(s)
        if m:
            cur_ftags = norm_tags(m.group(1))
            continue
        if HEADER_RE.match(s):
            if cur:
                blocks.append((cur_topic, list(cur_ftags), cur))
            cur = [s]
            in_block = True
            continue
        if s == "---":
            if cur:
                blocks.append((cur_topic, list(cur_ftags), cur))
                cur = []
            in_block = False
            continue
        if in_block or (s and not s.startswith("#")):
            if in_block:
                cur.append(ln.rstrip("\n"))
    if cur:
        blocks.append((cur_topic, list(cur_ftags), cur))
    return blocks


def parse_block(topic, ftags, raw_lines, idx):
    err = lambda reason: {"block": idx, "reason": reason}
    if not topic:
        return None, err("thiếu #TOPIC trước block")
    if not raw_lines:
        return None, err("block rỗng")
    m = HEADER_RE.match(raw_lines[0].strip())
    if not m:
        return None, err("thiếu header [MCQ|D:x] hoặc [TF|D:x]")
    qtype = m.group(1).upper()
    diff = int(m.group(2)) if m.group(2) else 1

    fields = {}
    last_key = None
    for ln in raw_lines[1:]:
        if not ln.strip():
            continue
        km = KEY_RE.match(ln.strip())
        if km and km.group(1) in VALID_KEYS or (km and km.group(1).upper() in ("Q", "ANS", "TAGS", "HINT", "ANALYSIS", "REASONING", "SOLUTION")):
            key = km.group(1)
            # chuẩn hóa key option về đúng case
            if key in ("A", "B", "C", "D", "a", "b", "c", "d"):
                pass
            elif key.upper() in VALID_KEYS:
                key = key.upper() if key.upper() in ("Q", "ANS", "TAGS", "HINT", "ANALYSIS", "REASONING", "SOLUTION") else key
            fields[key] = km.group(2).strip()
            last_key = key
        elif last_key in ("HINT", "ANALYSIS", "REASONING", "SOLUTION", "Q"):
            fields[last_key] += " " + ln.strip()
        else:
            return None, err(f"dòng lạ không rõ key: {ln.strip()[:60]}")

    tags = sorted(set(ftags) | set(norm_tags(fields.get("TAGS", ""))))
    base = {"topic": topic, "type": qtype, "difficulty": diff, "tags": tags}
    for k in ("content",):
        pass
    if "Q" not in fields or not fields["Q"]:
        return None, err("thiếu Q:")
    base["content"] = fields["Q"]
    for opt in ("hint", "analysis", "reasoning", "solution"):
        key = opt.upper()
        if fields.get(key):
            base[opt] = fields[key]

    if qtype == "MCQ":
        opts = [fields.get(x, "") for x in ("A", "B", "C", "D")]
        if any(not o for o in opts):
            return None, err("MCQ thiếu đủ A/B/C/D")
        ans = fields.get("ANS", "").strip().upper()
        if ans not in ("A", "B", "C", "D"):
            return None, err("MCQ ANS phải là A|B|C|D")
        base["options"] = opts
        base["answer"] = "ABCD".index(ans)
        expl = {}
        for k in ("A", "B", "C", "D"):
            ek = f"EXPLAIN_{k}"
            if fields.get(ek):
                expl[k] = fields[ek]
        if expl:
            base["explanations"] = expl
        return base, None
    else:
        stmts = [fields.get(x, "") for x in ("a", "b", "c", "d")]
        if any(not o for o in stmts):
            return None, err("TF thiếu đủ a/b/c/d")
        toks = fields.get("ANS", "").replace(",", " ").split()
        if len(toks) != 4:
            return None, err("TF ANS phải có 4 token, vd 'D S D S'")
        bools = [norm_tf_token(t) for t in toks]
        if any(b is None for b in bools):
            return None, err(f"TF ANS token lạ: {fields.get('ANS')}")
        arr = []
        for i, key in enumerate(("a", "b", "c", "d")):
            item = {"text": stmts[i], "answer": bools[i]}
            ek = f"EXPLAIN_{key}"
            if fields.get(ek):
                item["explanation"] = fields[ek]
            arr.append(item)
        base["statements"] = arr
        return base, None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("input")
    ap.add_argument("-o", "--output", default=None)
    args = ap.parse_args()
    with open(args.input, encoding="utf-8") as f:
        text = f.read()
    blocks = parse_file(text)
    questions, errors = [], []
    for i, (topic, ftags, raw) in enumerate(blocks, 1):
        q, e = parse_block(topic, ftags, raw, i)
        if q:
            questions.append(q)
        if e:
            e["raw"] = raw[:3]
            errors.append(e)
    out = {"source": args.input, "count": len(questions), "questions": questions, "errors": errors}
    s = json.dumps(out, ensure_ascii=False, indent=2)
    if args.output:
        with open(args.output, "w", encoding="utf-8") as f:
            f.write(s)
    else:
        print(s)
    if errors:
        sys.stderr.write(f"[warn] {len(errors)} block loi:\n")
        for e in errors:
            sys.stderr.write(f"  block {e['block']}: {e['reason']}\n")
    sys.stdout.write(f"OK: {len(questions)} questions -> {args.output or 'stdout'}\n")


if __name__ == "__main__":
    main()
