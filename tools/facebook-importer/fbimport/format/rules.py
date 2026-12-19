"""Category rules: keywords to categories, loaded from an optional categories.json."""
import json
import re

from .model import MAX_CATEGORY


class CategoryRules:
    """Picks a category from keywords. Rules keep the file order; the first category with a whole-word keyword in the text wins."""

    def __init__(self, default, rules=None):
        self.default = default
        self._rules = [(category, re.compile(r"\b(?:%s)\b" % "|".join(re.escape(word) for word in words), re.I))
                       for category, words in (rules or {}).items() if words]

    @staticmethod
    def load(path, default):
        """Reads a JSON object {"Category": ["keyword", ...], ...}; a category longer than 40 characters is refused."""
        with open(path, encoding="utf-8") as handle:
            rules = json.load(handle)
        too_long = [category for category in list(rules) + [default] if len(category) > MAX_CATEGORY or not category]
        if too_long:
            raise ValueError("category must be 1-%d characters: %s" % (MAX_CATEGORY, too_long[0]))
        return CategoryRules(default, rules)

    def category(self, text):
        """The category of a text, the default when no rule matches."""
        return next((category for category, pattern in self._rules if pattern.search(text)), self.default)
