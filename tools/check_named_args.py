"""Checks that every data-class constructor call uses field names that exist. Run: python3 tools/check_named_args.py"""
import os,re,glob
os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)),"..","app","src","main","java","com","allonapp","planner"))  # works from any folder
files=sorted(glob.glob('*.kt'))
src={f:open(f,encoding='utf-8').read() for f in files}
def strip(s):
    s=re.sub(r'/\*.*?\*/','',s,flags=re.S); s=re.sub(r'(?<!:)//[^\n]*','',s)
    return s
# data classes and their parameter names
classes={}
for f,s in src.items():
    for m in re.finditer(r'(?:data )?class (\w+)\(',strip(s)):
        i=m.end(); depth=1; j=i; t=strip(s)
        # re-find in stripped text
    t=strip(s)
    for m in re.finditer(r'data class (\w+)\(',t):
        i=m.end(); depth=1; j=i
        while depth and j<len(t):
            if t[j]=='(': depth+=1
            elif t[j]==')': depth-=1
            j+=1
        params=re.findall(r'(?:val|var)\s+(\w+)\s*:',t[i:j-1])
        classes[m.group(1)]=params
bad=0; checked=0
for f,s in src.items():
    t=strip(s)
    for name,params in classes.items():
        for m in re.finditer(r'(?<![\w.])%s\('%name,t):
            # skip the declaration itself
            before=t[max(0,m.start()-12):m.start()]
            if 'class ' in before: continue
            i=m.end(); depth=1; j=i; instr=False
            while depth and j<len(t):
                c=t[j]
                if c=='"': instr=not instr
                if not instr:
                    if c in '([{': depth+=1
                    elif c in ')]}': depth-=1
                j+=1
            args=t[i:j-1]
            # top-level named args:  name = value   (split on top-level commas)
            parts=[];d=0;cur='';ins=False
            for c in args:
                if c=='"': ins=not ins
                if not ins:
                    if c in '([{': d+=1
                    elif c in ')]}': d-=1
                    if c==',' and d==0: parts.append(cur); cur=''; continue
                cur+=c
            parts.append(cur)
            checked+=1
            positional=0
            for p in parts:
                p=p.strip()
                nm=re.match(r'^(\w+)\s*=(?!=)',p)
                if nm:
                    if nm.group(1) not in params:
                        bad+=1; print(f'{f}: {name}(...) has no parameter "{nm.group(1)}"  (has: {", ".join(params)})')
                elif p: positional+=1
            if positional>len(params):
                bad+=1; print(f'{f}: {name}(...) gets {positional} positional args but takes {len(params)}')
print(f'checked {checked} constructor calls of {len(classes)} data classes: {bad} problem(s)')
