from PIL import Image, ImageDraw, ImageFont
from make_logo import mark
RES="/home/claude/ap/Autopilot/app/src/main/res"
def font(w,s): return ImageFont.truetype(f"{RES}/font/poppins_{w}.ttf", s)
def build(dark, out):
    W,H=1200,800
    img=Image.new("RGBA",(W,H),(0,0,0,0))
    fg=(255,255,255,255) if dark else (20,18,60,255)
    track=(255,255,255,38) if dark else (20,18,60,34)
    m=mark(2048,1.0,fg=fg,track=track).crop((300,300,1748,1748)).resize((440,440),Image.LANCZOS)
    img.alpha_composite(m,((W-440)//2,40))
    d=ImageDraw.Draw(img)
    txt=(255,255,255,255) if dark else (20,18,60,255)
    sub=(190,188,255,255) if dark else (84,70,200,255)
    f=font("bold",132); w=d.textlength("Autopilot",font=f)
    d.text(((W-w)/2,500),"Autopilot",font=f,fill=txt)
    f2=font("medium",34); t="ONE APP  \u00b7  ONE DASHBOARD  \u00b7  YOUR ENTIRE DAY"; w2=d.textlength(t,font=f2)
    d.text(((W-w2)/2,690),t,font=f2,fill=sub)
    img.save(out)
build(True,f"{RES}/drawable/logo_dark.png")
build(False,f"{RES}/drawable/logo_light.png")
print("ok")
