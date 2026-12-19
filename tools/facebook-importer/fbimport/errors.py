"""Errors shared by the three layers; the CLI maps them to exit codes."""


class Blocked(Exception):
    """Facebook asks for a login, refuses, or limits the rate: the run stops and nothing is worked around (exit code 2)."""


class StoreError(Exception):
    """The store answered with an error status (exit code 1)."""

    def __init__(self, status, message):
        super().__init__(str(status) + " " + message)
        self.status = status
