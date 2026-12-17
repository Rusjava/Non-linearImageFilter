"""
Help-provider entry point for the OASYS 2.0 canvas help system.

The canvas resolves the widget "?" button and context-menu "Help" via a
``help://search?id=...`` URL that is answered by an ``orange.canvas.help``
entry point. ``HELP_LOCATIONS`` lists the directory containing the widget's
HTML help pages (it is a module attribute, not a function, because
``importlib.metadata.EntryPoint.load`` returns the attribute as-is).
"""

import os

__all__ = ["HELP_LOCATIONS"]

HELP_LOCATIONS = [os.path.join(os.path.dirname(os.path.abspath(__file__)), "help") + os.sep]
