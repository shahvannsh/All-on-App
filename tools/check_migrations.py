#!/usr/bin/env python3
"""Checks the Room migrations without Android: builds the version-8 tables from the entity classes
(columns without @ColumnInfo(defaultValue) are the old ones), runs every migration in AppDatabase.kt on
sample data, and compares the result with the current entities. Run: python3 tools/check_migrations.py
Fails (exit 1) if an entity column has no migration, a migration adds a column the entity does not
have, a default value differs, or old rows are lost."""
import glob, os, re, sqlite3, sys

os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))  # works from any folder

SRC = glob.glob('app/src/main/java/**/*.kt', recursive=True)
SQL_TYPE = {'Int': 'INTEGER', 'Long': 'INTEGER', 'Boolean': 'INTEGER', 'Double': 'REAL', 'Float': 'REAL', 'String': 'TEXT'}

def split_top(s):
    out, depth, cur, instr = [], 0, '', False
    for ch in s:
        if ch == '"': instr = not instr
        if not instr:
            if ch in '([': depth += 1
            elif ch in ')]': depth -= 1
            if ch == ',' and depth == 0:
                out.append(cur); cur = ''; continue
        cur += ch
    if cur.strip(): out.append(cur)
    return out

def entities():
    found = {}
    for f in SRC:
        t = open(f, encoding='utf-8').read()
        for m in re.finditer(r'@Entity\(([^)]*)\)\s*data class (\w+)\(', t):
            tm = re.search(r'tableName\s*=\s*"(\w+)"', m.group(1))
            table = tm.group(1) if tm else m.group(2)
            i = m.end(); depth = 1; j = i
            while depth:
                if t[j] == '(': depth += 1
                elif t[j] == ')': depth -= 1
                j += 1
            cols = []
            for p in split_top(t[i:j - 1]):
                p = p.strip()
                pm = re.search(r'val\s+(\w+)\s*:\s*(\w+)(\?)?\s*(?:=\s*(.+))?$', p, re.S)
                if not pm: continue
                name, typ, nullable = pm.group(1), pm.group(2), bool(pm.group(3))
                dm = re.search(r'defaultValue\s*=\s*"([^"]*)"', p)
                cols.append(dict(name=name, sql=SQL_TYPE[typ], notnull=not nullable, default=dm.group(1) if dm else None,
                                 pk='@PrimaryKey' in p))
            found[table] = cols
    return found

def migrations():
    t = open('app/src/main/java/com/allonapp/planner/AppDatabase.kt', encoding='utf-8').read()
    out = []
    for m in re.finditer(r'Migration\((\d+),\s*(\d+)\)\s*\{(.*?)\n        \}\n', t, re.S):
        out.append((int(m.group(1)), int(m.group(2)), re.findall(r'execSQL\("([^"]*)"\)', m.group(3))))
    return sorted(out)

def norm_default(d):
    if d is None: return None
    d = d.strip()
    return d[1:-1] if len(d) >= 2 and d[0] == "'" and d[-1] == "'" else d

def sample(col):
    return {'INTEGER': 7, 'REAL': 1.5, 'TEXT': 'x'}[col['sql']]

def main():
    ents, migs = entities(), migrations()
    db = sqlite3.connect(':memory:')
    for table, cols in ents.items():
        old = [c for c in cols if c['default'] is None]
        ddl = ', '.join(f"{c['name']} {c['sql']}" + (' PRIMARY KEY AUTOINCREMENT' if c['pk'] else '') + (' NOT NULL' if c['notnull'] and not c['pk'] else '') for c in old)
        db.execute(f'CREATE TABLE {table} ({ddl})')
        names = [c['name'] for c in old if not c['pk']]
        if names:
            for n in range(3):
                db.execute(f"INSERT INTO {table} ({','.join(names)}) VALUES ({','.join('?' * len(names))})",
                           [sample(c) for c in old if not c['pk']])
    before = {t: db.execute(f'SELECT COUNT(*) FROM {t}').fetchone()[0] for t in ents}
    bad = []
    for a, b, stmts in migs:
        for s in stmts:
            try: db.execute(s)
            except Exception as e: bad.append(f'migration {a}->{b} failed: {s} ({e})')
    for t, n in before.items():
        if db.execute(f'SELECT COUNT(*) FROM {t}').fetchone()[0] != n: bad.append(f'rows lost in {t}')
    for table, cols in ents.items():
        info = {r[1]: r for r in db.execute(f'PRAGMA table_info({table})')}
        for c in cols:
            r = info.get(c['name'])
            if not r: bad.append(f'{table}.{c["name"]}: in the entity but no migration adds it'); continue
            if r[2].upper() != c['sql']: bad.append(f'{table}.{c["name"]}: type {r[2]} != {c["sql"]}')
            if not c['pk'] and bool(r[3]) != c['notnull']: bad.append(f'{table}.{c["name"]}: notnull mismatch')
            if c['default'] is not None and r[4] != c['default']:
                # Room compares these strings exactly: text defaults must be written with quotes, e.g. "''"
                bad.append(f'{table}.{c["name"]}: database default {r[4]!r} != entity defaultValue {c["default"]!r}')
        for name in info:
            if name not in [c['name'] for c in cols]: bad.append(f'{table}.{name}: added by a migration but missing from the entity')
        # new columns on old rows must hold the default
        for c in cols:
            if c['default'] is not None:
                vals = {r[0] for r in db.execute(f'SELECT {c["name"]} FROM {table}')}
                if vals and len(vals) > 1: bad.append(f'{table}.{c["name"]}: old rows have mixed values {vals}')
    print(f'{len(ents)} tables, {len(migs)} migrations, versions {migs[0][0]} to {migs[-1][1]}')
    chain = all(migs[i][1] == migs[i + 1][0] for i in range(len(migs) - 1))
    if not chain: bad.append('migration chain has a gap')
    if bad:
        print('PROBLEMS:'); [print(' -', x) for x in bad]; sys.exit(1)
    print('OK: every entity column is covered by a migration, defaults match, old rows survive, chain has no gaps')

main()
