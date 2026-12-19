"""Text cleaning of raw posts: Facebook chrome, watermark lines, header, truncation marks. Ported from mitady-trano."""
import re

TRUNC = re.compile(r"(…|\.\.\.)\s*(en )?(voir|afficher) plus\s*$|see more\s*$", re.I)
NOISE = re.compile(r"^(·|rejoindre|suivre|j.aime|commenter|partager|(en )?voir plus|voir moins|see less|\d{1,5})$"
                   r"|^commenter en tant que\b|^comment as\b"
                   r"|\b(amis?|ami\(e\)s)\b.*\bmembres?\b|\bmembres?\b.*\b(amis?|ami\(e\)s)\b|\ben sont membres\b", re.I)
_TIME = re.compile(r"^(il y a .+|\d+\s*(min|mn|h|j|d|sem|w)|hier.*|yesterday.*|\d+ (minutes?|hours?|days?) ago|.*\d{1,2}:\d{2})$", re.I)
_TAIL_FOLD = re.compile(r"\s+(voir moins|see less)\s*$", re.I)


def clean(text):
    """Drops zero-width/joiner characters, one-character lines and the "Facebook" watermark lines."""
    lines = (line.strip() for line in text.replace("͏", "").replace("​", "").split("\n"))
    return "\n".join(line for line in lines if len(line) > 1 and line != "Facebook")


def tidy(text):
    """Drops the UI around the post: "X et 3 amis sont membres", Rejoindre, reaction counts, "See more", "Commenter en tant que"."""
    kept = (_TAIL_FOLD.sub("", line).rstrip() for line in TRUNC.sub("", text).split("\n"))
    return "\n".join(line for line in kept if not NOISE.search(line.strip()))


def strip_header(text):
    """Drops the group name, author and timestamp lines that open a feed item (up to the last timestamp line within 6 lines)."""
    lines = text.split("\n")
    stamps = [i for i, line in enumerate(lines[:6]) if _TIME.match(line.strip())]
    return "\n".join(lines[stamps[-1] + 1:]) if stamps else text


def clean_text(raw):
    """The cleaned body of a raw post: clean, tidy, header stripped."""
    return strip_header(tidy(clean(raw))).strip()
