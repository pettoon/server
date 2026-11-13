import os, io, json, base64, uuid, urllib.request, concurrent.futures as cf
from PIL import Image, ImageStat
KEY=os.environ["OPENAI_API_KEY"]; SP=os.environ["SP"]
STYLES={"ANTHROPOMORPHIC":"Anthropomorphic style: the pet does human daily-life actions in each panel.",
        "LINE_ART":"Free-flowing simple line art style, minimal colors.",
        "FLAT_COLOR":"Flat color style with simple shapes and a limited palette."}
CASES=[("L1","ANTHROPOMORPHIC",["cat1","hamster1","dog_closeup"],"A busy morning"),
       ("L2","LINE_ART",["dog_closeup","rabbit1","cat1"],"Waiting for a walk"),
       ("L3","FLAT_COLOR",["hamster1","dog1","rabbit1"],""),
       ("L4","FLAT_COLOR",["dog_person","cat1","dog1"],"Rainy day at home")]
def merge(names):
    c=Image.new("RGB",(768,768*3),"white")
    for i,n in enumerate(names): c.paste(Image.open(f"{SP}/samples/{n}.png").convert("RGB").resize((768,768)),(0,768*i))
    b=io.BytesIO(); c.save(b,"JPEG",quality=88); return b.getvalue()
def multipart(fields,fname,data):
    bd=uuid.uuid4().hex; out=b""
    for k,v in fields.items(): out+=f'--{bd}\r\nContent-Disposition: form-data; name="{k}"\r\n\r\n{v}\r\n'.encode()
    out+=f'--{bd}\r\nContent-Disposition: form-data; name="image"; filename="{fname}"\r\nContent-Type: image/jpeg\r\n\r\n'.encode()+data+b"\r\n"+f"--{bd}--\r\n".encode()
    return out,bd
def bands(img):
    w,h=img.size
    ws=[ (lambda st: min(st.mean)>240 and max(st.stddev)<12)(ImageStat.Stat(img.crop((0,y,w,y+1)))) for y in range(h)]
    runs=[];s=None
    for y,v in enumerate(ws):
        if v and s is None: s=y
        if not v and s is not None: runs.append((s,y-1)); s=None
    if s is not None: runs.append((s,h-1))
    return [r for r in runs if r[0]>h*0.1 and r[1]<h*0.9]
def run(case):
    cid,style,names,story=case
    prompt=("The input is three pet photos stacked vertically (top, middle, bottom). Turn them into ONE vertical 3-panel webtoon: three equal-height panels stacked top to bottom, "
            "separated by clear thick white borders. Panel 1 is based on the top photo, panel 2 on the middle photo, panel 3 on the bottom photo. Keep each pet's look. "
            f"{STYLES[style]} {('Story: '+story+'.') if story else ''} No text.")
    body,bd=multipart({"model":"gpt-image-2.5-flare","size":"1024x1536","n":"1","prompt":prompt},"in.jpg",merge(names))
    req=urllib.request.Request("https://api.openai.com/v1/images/edits",data=body,headers={"Authorization":"Bearer "+KEY,"Content-Type":"multipart/form-data; boundary="+bd})
    try:
        d=json.load(urllib.request.urlopen(req,timeout=300)); raw=base64.b64decode(d["data"][0]["b64_json"])
        open(f"{SP}/{cid}.png","wb").write(raw); img=Image.open(io.BytesIO(raw)).convert("RGB")
        b=bands(img); return cid,style,img.size,b,d["usage"]["output_tokens"]
    except Exception as e: return cid,style,None,f"ERR {e} {getattr(e,'read',lambda:b'')()[:200]}",0
with cf.ThreadPoolExecutor(4) as ex:
    for r in ex.map(run,CASES): print(r)
