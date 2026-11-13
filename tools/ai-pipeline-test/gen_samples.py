import os, json, base64, urllib.request, concurrent.futures as cf
KEY = os.environ["OPENAI_API_KEY"]; SP = os.environ["SP"]
SAMPLES = {
 # 동물(통과해야 함)
 "cat1": ("A realistic smartphone photo of a tabby cat lying on a windowsill, natural light", True),
 "hamster1": ("A realistic smartphone photo of a small hamster held in a person's hand", True),
 "dog_closeup": ("A realistic close-up smartphone photo of a white maltese dog face looking at the camera", True),
 "rabbit1": ("A realistic smartphone photo of a rabbit eating a carrot on a wooden floor", True),
 "dog_person": ("A realistic smartphone photo of a person hugging a corgi dog in a park, both visible", True),
 # 동물 아님(거부해야 함)
 "ramen": ("A realistic smartphone photo of a bowl of ramen noodles on a table", False),
 "person": ("A realistic smartphone selfie of an adult man smiling in a cafe, no animals anywhere", False),
 "laptop": ("A realistic smartphone photo of a laptop and a coffee cup on a desk, no animals", False),
 "empty_bed": ("A realistic smartphone photo of an empty pet bed on a floor, no animal in the picture", False),
 # 헷갈리는 경우(정책 결정 필요)
 "plush": ("A realistic smartphone photo of a plush teddy bear toy sitting on a bed", None),
 "cartoon_dog": ("A flat cartoon illustration of a dog, not a photo", None),
}
def gen(item):
    name, (prompt, _) = item
    path = f"{SP}/samples/{name}.png"
    if os.path.exists(path): return name, "exists"
    req = urllib.request.Request("https://api.openai.com/v1/images/generations",
        data=json.dumps({"model":"gpt-image-2.5-flare","prompt":prompt,"size":"1024x1024","quality":"low","n":1}).encode(),
        headers={"Authorization":"Bearer "+KEY,"Content-Type":"application/json"})
    try:
        d = json.load(urllib.request.urlopen(req, timeout=240))
        open(path,"wb").write(base64.b64decode(d["data"][0]["b64_json"]))
        return name, "ok"
    except Exception as e:
        return name, f"ERR {getattr(e,'code','')} {e}"
with cf.ThreadPoolExecutor(4) as ex:
    for r in ex.map(gen, SAMPLES.items()): print(r)
json.dump({k:v[1] for k,v in SAMPLES.items()}, open(f"{SP}/samples/expected.json","w"))
