import os, re, sys
FORBIDDEN = [
    (r"AlertDialog\.Builder", "Запрещён AlertDialog.Builder — используй UiKit.showConfirmDialog / showInputDialog"),
    (r"ProgressDialog", "Запрещён ProgressDialog — используй UiKit.spinner"),
    (r"DatePickerDialog|TimePickerDialog", "Запрещены системные пикеры — используй UiKit"),
]
errors = []
for root, _, files in os.walk("src/ru/hen/tai"):
    for fn in files:
        if not fn.endswith(".java"): continue
        p = os.path.join(root, fn)
        txt = open(p, encoding="utf-8").read()
        for pat, msg in FORBIDDEN:
            if re.search(pat, txt): errors.append(f"[UI-LINT] {p}: {msg}")
if errors:
    print("\n".join(errors)); sys.exit(1)
print("[UI-LINT] OK — единый дизайн-код UiKit подтверждён!")
