import os, json, base64, io, time, sys, urllib.request, urllib.error, concurrent.futures as cf
from PIL import Image
KEY = os.environ["OPENAI_API_KEY"]; SP = os.environ["SP"]
MODELS = sys.argv[1].split(",")
exp = json.load(open(f"{SP}/samples/expected.json"))
EXPECT = {k: ("animal_photo" if v is True else "none" if v is False else "toy_or_drawing") for k, v in exp.items()}
EXPECT["dog1"] = "animal_photo"
CATS = ["animal_photo", "toy_or_drawing", "none"]
RULES = ("You screen photos for a pet-webtoon app. For each image/panel decide the category of its MAIN subject: "
         "'animal_photo' = a real living animal (dog, cat, hamster, rabbit, bird, etc.) appears in a photograph; "
         "'toy_or_drawing' = plush toy, figurine, statue, cartoon, drawing or illustration of an animal; "
         "'none' = no animal (people only, food, objects, empty pet bed, scenery). A person together with a real animal counts as animal_photo.")

def jpeg_b64(img, w):
    img = img.convert("RGB").resize((w, w))
    b = io.BytesIO(); img.save(b, "JPEG", quality=85); return base64.b64encode(b.getvalue()).decode()

def call(model, content, n):
    schema = {"type":"json_schema","json_schema":{"name":"r","strict":True,"schema":{"type":"object","additionalProperties":False,
        "properties":{"panels":{"type":"array","items":{"type":"string","enum":CATS},"minItems":n,"maxItems":n}},"required":["panels"]}}}
    body = {"model":model,"messages":[{"role":"system","content":RULES},{"role":"user","content":content}],
            "response_format":schema,"max_completion_tokens":3000}
    for attempt in range(3):
        req = urllib.request.Request("https://api.openai.com/v1/chat/completions", data=json.dumps(body).encode(),
              headers={"Authorization":"Bearer "+KEY,"Content-Type":"application/json"})
        t = time.time()
        try:
            d = json.load(urllib.request.urlopen(req, timeout=120))
            u = d["usage"]; reas = (u.get("completion_tokens_details") or {}).get("reasoning_tokens", 0)
            return json.loads(d["choices"][0]["message"]["content"])["panels"], time.time()-t, u["prompt_tokens"], u["completion_tokens"], reas, None
        except urllib.error.HTTPError as e:
            msg = e.read().decode()[:300]
            if "max_completion_tokens" in msg and "max_tokens" in msg and "max_tokens" not in body: pass
            if e.code == 429 and attempt < 2: time.sleep(3); continue
            return None, time.time()-t, 0, 0, 0, f"HTTP {e.code} {msg}"
        except Exception as e:
            return None, time.time()-t, 0, 0, 0, f"{type(e).__name__} {e}"

def single(model, name):
    img = Image.open(f"{SP}/samples/{name}.png")
    c = [{"type":"text","text":"Classify this image. Return one entry in panels."},
         {"type":"image_url","image_url":{"url":"data:image/jpeg;base64,"+jpeg_b64(img,512),"detail":"low"}}]
    return call(model, c, 1)

MERGED = {"all_animals":["dog1","cat1","rabbit1"], "mid_ramen":["dog1","ramen","cat1"], "top_person":["person","dog_closeup","hamster1"],
          "none_all":["ramen","person","laptop"], "mixed3":["dog_person","empty_bed","plush"], "all_animals2":["cat1","hamster1","dog_closeup"]}
def merged(model, names):
    ims = [Image.open(f"{SP}/samples/{n}.png").convert("RGB").resize((512,512)) for n in names]
    canvas = Image.new("RGB",(512,512*3)); [canvas.paste(im,(0,512*i)) for i,im in enumerate(ims)]
    b = io.BytesIO(); canvas.save(b,"JPEG",quality=85)
    c = [{"type":"text","text":"This image has 3 square panels stacked top to bottom. Classify each panel in order (top, middle, bottom)."},
         {"type":"image_url","image_url":{"url":"data:image/jpeg;base64,"+base64.b64encode(b.getvalue()).decode(),"detail":"high"}}]
    return call(model, c, 3)

def run_model(model):
    out = {"model":model,"single":{}, "merged":{}, "err":None}
    for name in EXPECT:
        r = single(model, name); out["single"][name] = r
        if r[5] and "model" in r[5].lower() and r[0] is None and name == list(EXPECT)[0]:
            out["err"] = r[5]; return out
    for k, names in MERGED.items(): out["merged"][k] = (merged(model, names), names)
    return out

with cf.ThreadPoolExecutor(5) as ex: results = list(ex.map(run_model, MODELS))
json.dump(results, open(f"{SP}/classify_results.json","w"), ensure_ascii=False, default=str)
for r in results:
    s = r["single"]; ok = lat = pt = ct = rt = n = fail = 0; wrong = []
    for name, (pan, t, p, c, rs, err) in s.items():
        if err or pan is None: fail += 1; continue
        n += 1; lat += t; pt += p; ct += c; rt += rs
        want = EXPECT[name]
        good = pan[0] == want or (want == "toy_or_drawing" and pan[0] in ("toy_or_drawing","none"))
        if good: ok += 1
        else: wrong.append(f"{name}:{pan[0]}")
    mok = 0; mn = 0; mwrong = []
    for k, ((pan, t, p, c, rs, err), names) in r["merged"].items():
        if err or pan is None: mwrong.append(f"{k}:ERR"); continue
        mn += 1
        want = [EXPECT[x] for x in names]
        good = all(a == b or (b == "toy_or_drawing" and a in ("toy_or_drawing","none")) for a, b in zip(pan, want))
        if good: mok += 1
        else: mwrong.append(f"{k}:{pan}")
    first_err = next((v[5] for v in s.values() if v[5]), None)
    print(f"{r['model']:18} single {ok}/{len(s)} (fail {fail}) avg {lat/max(n,1):.1f}s in/out/reason tok {pt//max(n,1)}/{ct//max(n,1)}/{rt//max(n,1)} | merged {mok}/{len(r['merged'])} | wrong {wrong} {mwrong} {('ERR '+first_err[:160]) if first_err else ''}")
