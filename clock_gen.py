from PIL import Image, ImageDraw
import math, os

def make_clock(size):
    img = Image.new('RGBA', (size, size), (0,0,0,0))
    d = ImageDraw.Draw(img)
    c = size // 2
    r = int(size * 0.42)
    ring_w = max(2, int(size * 0.09))

    # White ring outline only (transparent inside) — status bar icons
    # must be a flat white silhouette on transparent background
    d.ellipse([c-r, c-r, c+r, c+r], outline=(255,255,255,255), width=ring_w)

    # Hour hand
    hx = c + int(r*0.45*math.cos(math.radians(-60)))
    hy = c + int(r*0.45*math.sin(math.radians(-60)))
    d.line([(c,c),(hx,hy)], fill=(255,255,255,255), width=max(2,size//14))

    # Minute hand
    mx = c + int(r*0.65*math.cos(math.radians(-90)))
    my = c + int(r*0.65*math.sin(math.radians(-90)))
    d.line([(c,c),(mx,my)], fill=(255,255,255,255), width=max(2,size//18))

    # Center dot
    cd = max(2, size//14)
    d.ellipse([c-cd,c-cd,c+cd,c+cd], fill=(255,255,255,255))

    return img

sizes = {'mdpi':24,'hdpi':36,'xhdpi':48,'xxhdpi':72,'xxxhdpi':96}
base = 'android/app/src/main/res'
for density, px in sizes.items():
    folder = os.path.join(base, f'drawable-{density}')
    os.makedirs(folder, exist_ok=True)
    make_clock(px).save(os.path.join(folder, 'ic_stat_clock.png'))
    print(f'Saved {density} {px}px')
print('Clock icon done!')