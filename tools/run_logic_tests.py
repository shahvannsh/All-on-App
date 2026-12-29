#!/usr/bin/env python3
"""Runs the project's pure-logic unit tests on a plain JVM, without Android or Gradle.
It copies the Android-free parts of the app (planner, quests, CSV, weather parser, ...) and app/src/test/.../LogicTest.kt
into a temp folder, adds tiny stand-ins for JUnit and org.json, compiles with kotlinc and runs every test class.
Needs: Java and kotlinc 2.x (set KOTLINC=/path/to/kotlinc/bin/kotlinc, or have kotlinc on PATH).
It does NOT test anything that uses Android, Compose, Room or Google libraries: only a real build does that.
Run: python3 tools/run_logic_tests.py"""
import os, re, subprocess, sys, tempfile, shutil

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
SRC = os.path.join(ROOT, 'app/src/main/java/com/allonapp/planner/')
TEST = os.path.join(ROOT, 'app/src/test/java/com/allonapp/planner/LogicTest.kt')

def read(name): return open(SRC + name, encoding='utf-8').read()
def body(text):  # drop package and import lines
    return '\n'.join(l for l in text.split('\n') if not l.startswith('package ') and not l.startswith('import '))
def between(text, a, b): return text[text.index(a):text.index(b)]
def brace_end(text, start):
    i = text.index('{', start); depth = 0
    for j in range(i, len(text)):
        if text[j] == '{': depth += 1
        elif text[j] == '}':
            depth -= 1
            if depth == 0: return j + 1
    raise ValueError('unbalanced')

def build_pure():
    parts = []
    parts.append(body(read('Projects.kt')))
    fl = read('Flashcards.kt')
    s = min(i for i in (fl.find('enum class Rating'), fl.find('data class Flashcard')) if i >= 0)
    parts.append(fl[s:brace_end(fl, fl.index('object Sm2'))])
    h = read('Habit.kt'); parts.append(h[h.index('fun currentStreak('):])
    parts.append(re.search(r'fun fmtMin\(.*\n', read('Timetable.kt')).group(0))
    c = read('Csv.kt'); parts.append('object Csv {\n' + between(c, '    fun cell(', '    suspend fun tasks') + '}\n')
    parts.append(between(read('WeatherApi.kt'), 'data class WakeForecast', '/** OpenWeather when'))
    m = read('WorkoutMusic.kt'); parts.append('object WorkoutMusic {\n' + between(m, '    fun isValid', '    fun setLink').replace('/** Only', '/* Only') + '}\n')
    parts.append(between(read('DayPlanner.kt'), 'enum class BlockKind', 'data class DayPlanResult'))
    parts.append(between(read('Quests.kt'), 'enum class QuestType', '/** Reads today'))
    parts.append(between(read('TaskCsv.kt'), '/** Reads CSV text', '/** Writes the imported'))
    parts.append(body(read('WidgetText.kt')))
    parts.append(body(read('NextRing.kt')))
    head = 'package com.allonapp.planner\nimport org.json.JSONObject\nimport java.text.SimpleDateFormat\nimport java.util.Locale\nimport java.util.Calendar\n'
    return head + '\n'.join(parts)

JUNIT = '''package org.junit
annotation class Test
object Assert {
    fun assertEquals(a: Any?, b: Any?) { if (a != b) throw AssertionError("expected <$a> but was <$b>") }
    fun assertEquals(a: Double, b: Double, d: Double) { if (Math.abs(a - b) > d) throw AssertionError("expected <$a> but was <$b>") }
    fun assertTrue(c: Boolean) { if (!c) throw AssertionError("expected true") }
    fun assertTrue(m: String, c: Boolean) { if (!c) throw AssertionError(m) }
    fun assertFalse(c: Boolean) { if (c) throw AssertionError("expected false") }
    fun assertFalse(m: String, c: Boolean) { if (c) throw AssertionError(m) }
    fun fail(m: String) { throw AssertionError(m) }
}
'''
JSON = '''package org.json
class JSONArray(private val l: List<Any?>) {
    fun length() = l.size
    fun optJSONObject(i: Int): JSONObject? = (l.getOrNull(i) as? Map<*, *>)?.let { JSONObject(it, Unit) }
}
class JSONObject(private val m: Map<*, *>, @Suppress("UNUSED_PARAMETER") x: Unit) {
    constructor(src: String) : this(Parser(src).value() as? Map<*, *> ?: throw RuntimeException("not an object"), Unit)
    fun optJSONObject(k: String): JSONObject? = (m[k] as? Map<*, *>)?.let { JSONObject(it, Unit) }
    fun optJSONArray(k: String): JSONArray? = (m[k] as? List<*>)?.let { JSONArray(it) }
    fun optInt(k: String, d: Int): Int = (m[k] as? Number)?.toInt() ?: d
    fun optDouble(k: String, d: Double): Double = (m[k] as? Number)?.toDouble() ?: d
    fun optString(k: String): String = (m[k] as? String) ?: ""
    fun optString(k: String, d: String): String = (m[k] as? String) ?: d
}
class Parser(private val s: String) {
    private var i = 0
    private fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
    fun value(): Any? { ws(); return when (s[i]) {
        '{' -> { i++; val m = LinkedHashMap<String, Any?>(); ws(); if (s[i] == '}') { i++; return m }
            while (true) { ws(); val k = str(); ws(); i++; m[k] = value(); ws(); if (s[i] == ',') { i++ } else { i++; break } }; m }
        '[' -> { i++; val l = ArrayList<Any?>(); ws(); if (s[i] == ']') { i++; return l }
            while (true) { l.add(value()); ws(); if (s[i] == ',') { i++ } else { i++; break } }; l }
        '"' -> str()
        't' -> { i += 4; true } 'f' -> { i += 5; false } 'n' -> { i += 4; null }
        else -> { val st = i; while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++; s.substring(st, i).toDouble() }
    } }
    private fun str(): String { i++; val sb = StringBuilder(); while (s[i] != '"') { if (s[i] == '\\\\') i++; sb.append(s[i]); i++ }; i++; return sb.toString() }
}
'''

def main():
    kotlinc = os.environ.get('KOTLINC') or shutil.which('kotlinc')
    if not kotlinc:
        for cand in ('/home/claude/work/kotlinc/bin/kotlinc', os.path.expanduser('~/kotlinc/bin/kotlinc')):
            if os.path.exists(cand): kotlinc = cand
    if not kotlinc: sys.exit('kotlinc not found: set KOTLINC=/path/to/kotlinc/bin/kotlinc')
    work = tempfile.mkdtemp(prefix='logictests_')
    t = open(TEST, encoding='utf-8').read()
    i = t.find('class BackupCryptoTest')
    if i >= 0:
        j = t.find('\nclass ', i + 5); t = t[:i] + (t[j + 1:] if j >= 0 else '')   # needs Android crypto stores
    names = re.findall(r'^class (\w+Test)\b', t, re.M)
    t = t.replace('import org.junit.Assert.assertEquals', 'import org.junit.Assert.assertEquals')
    open(work + '/Pure.kt', 'w', encoding='utf-8').write(build_pure())
    open(work + '/Tests.kt', 'w', encoding='utf-8').write(t)
    open(work + '/Junit.kt', 'w').write(JUNIT)
    os.makedirs(work + '/org/json'); open(work + '/org/json/J.kt', 'w').write(JSON)
    open(work + '/Run.kt', 'w').write('package com.allonapp.planner\nfun main() {\n  var pass = 0; var failed = 0\n  for (cls in listOf(%s)) {\n    val j = cls.java\n    val inst = j.getDeclaredConstructor().newInstance()\n    for (m in j.declaredMethods.sortedBy { it.name }) {\n      if (m.annotations.none { it.annotationClass.simpleName == "Test" }) continue\n      try { m.invoke(inst); pass++ } catch (e: java.lang.reflect.InvocationTargetException) { failed++; println("FAIL ${j.simpleName}.${m.name}: ${e.cause}") }\n    }\n  }\n  println("passed=$pass failed=$failed")\n  if (failed > 0) System.exit(1)\n}\n' % ', '.join(n + '::class' for n in names))
    r = subprocess.run([kotlinc, 'Pure.kt', 'Tests.kt', 'Junit.kt', 'org/json/J.kt', 'Run.kt', '-d', 'out.jar'], cwd=work, capture_output=True, text=True)
    errs = [l for l in (r.stdout + r.stderr).split('\n') if 'error:' in l]
    if r.returncode != 0 or errs:
        print('COMPILE ERRORS:'); print('\n'.join(errs[:20])); sys.exit(2)
    stdlib = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(kotlinc))), 'lib', 'kotlin-stdlib.jar')
    p = subprocess.run(['java', '-cp', f'{work}/out.jar:{stdlib}', 'com.allonapp.planner.RunKt'], capture_output=True, text=True)
    print(p.stdout.strip()); print(p.stderr.strip()[:500])
    print('test classes:', ', '.join(names))
    shutil.rmtree(work, ignore_errors=True)
    sys.exit(p.returncode)

main()
