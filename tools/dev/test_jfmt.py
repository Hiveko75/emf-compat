"""Offline checks for Java whitespace formatting."""
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import jfmt


class FormattingTest(unittest.TestCase):
    def test_java_operators_and_structure(self):
        for source, expected in (
                ("a=1;b=2;", "a = 1;\nb = 2;"),
                ("if(x<y&&z>0){go();}", "if (x < y && z > 0) { go(); }"),
                ("  a();b(); // comment", "  a();\n  b(); // comment"),
                ("case 1:break;", "case 1:break;"),
                ("v=ok?a:b;", "v = ok ? a : b;"),
                ("for(Item x:items){}", "for (Item x : items) {}"),
                ("a=1e-2+x;", "a = 1e-2 + x;"),
                ("List<Foo> t=List.of(a,b);", "List<Foo> t = List.of(a, b);"),
                ("return -1;", "return -1;")):
            with self.subTest(source=source):
                self.assertEqual(expected, jfmt.fmt(source))
                self.assertEqual(expected, jfmt.fmt(expected))

    def test_literals_and_comments(self):
        for atom in ('"a=b; c"', "'x'", '"a\\"b"', '"""a=b\nc"""', '/* = */', '// x=y',
                     '/* missing', '"""unclosed', '"unfinished'):
            self.assertEqual([(False, atom)], jfmt.segments(atom))
            self.assertEqual(atom, jfmt.fmt(atom))
        self.assertEqual("x = 1; // x=2\ny = 3;", jfmt.fmt("x=1; // x=2\ny=3;"))

    def test_generics_shifts_and_braces(self):
        for value in ("T.<Foo>go()", "public <T>", "Map<K,List<V>>", "List<?>", "x>>>2", "x<<1", "x>=2"):
            self.assertEqual(value, jfmt.angles(value))
        for value in ("x   <  y", "x   >  y"):
            self.assertEqual(" ".join(value.split()), jfmt.angles(value))
        self.assertEqual("x < ", jfmt.angles("x<"))
        self.assertEqual(" < y", jfmt.angles("<y"))
        self.assertEqual(["for(;;){a();b();}"], jfmt.split_statements("for(;;){a();b();}", []))
        self.assertEqual(["x;", "y"], jfmt.split_statements("x;y", []))

    def test_invalid_destinations(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            outside = root / "Other.java"
            outside.write_text("x=1;")
            with patch.object(Path, "cwd", return_value=root / "src"), self.assertRaises(ValueError):
                jfmt.java_source(outside)
            with self.assertRaises(ValueError):
                jfmt.java_source(root / "notes.txt")
            (root / "directory.java").mkdir()
            with self.assertRaises(ValueError):
                jfmt.java_source(root / "directory.java")
            with outside.open("wb") as target:
                target.truncate(8 * 1024 * 1024 + 1)
            with patch.object(Path, "cwd", return_value=root.resolve()), self.assertRaises(ValueError):
                jfmt.java_source(outside)

    def test_unsafe_changes_never_reach_disk(self):
        with tempfile.TemporaryDirectory() as tmp:
            self.enterContext(patch.object(Path, "cwd", return_value=Path(tmp).resolve()))
            path = Path(tmp) / "Sample.java"
            path.write_text("x=1;")
            with patch.object(jfmt, "tidy", return_value="x = 2;"):
                jfmt.main([path])
            self.assertEqual("x=1;", path.read_text())
            jfmt.main([path, path])
            self.assertEqual("x = 1;", path.read_text())
