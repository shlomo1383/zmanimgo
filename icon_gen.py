from PIL import Image, ImageDraw
import math, os

BLUE  = (26, 171, 240)
GOLD  = (255, 204, 0)
GOLD2 = (255, 217, 48)
RING  = (204, 119, 0)
HAND  = (122, 56, 0)

SIZES = {
    "mipmap-mdpi":    48,
    "mipmap-hdpi":    72,
    "mipmap-xhdpi":   96,
    "mipmap-xxhdpi":  144,
    "mipmap-xxxhdpi": 192,
}

def draw_icon(S):
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    cx, cy = S // 2, S // 2

    # Rounded square background
    r = int(S * 0.22)
    d.rounded_rectangle([0, 0, S-1, S-1], radius=r, fill=BLUE + (255,))

    # Sun rays — 12 triangular spikes
    sun_r   = int(S * 0.29)
    ray_tip = int(S * 0.47)
    ray_w   = int(S * 0.065)
    for i in range(12):
        ang = math.radians(i * 30 - 90)
        tip_x = cx + ray_tip * math.cos(ang)
        tip_y = cy + ray_tip * math.sin(ang)
        perp  = ang + math.pi / 2
        b1x = cx + sun_r * math.cos(ang) + ray_w * math.cos(perp)
        b1y = cy + sun_r * math.sin(ang) + ray_w * math.sin(perp)
        b2x = cx + sun_r * math.cos(ang) - ray_w * math.cos(perp)
        b2y = cy + sun_r * math.sin(ang) - ray_w * math.sin(perp)
        d.polygon([(tip_x, tip_y), (b1x, b1y), (b2x, b2y)], fill=GOLD + (255,))

    # Sun circle
    d.ellipse([cx-sun_r, cy-sun_r, cx+sun_r, cy+sun_r], fill=GOLD2 + (255,))

    # Clock ring
    rw = max(1, int(S * 0.013))
    d.ellipse([cx-sun_r+rw, cy-sun_r+rw, cx+sun_r-rw, cy+sun_r-rw],
              outline=RING + (255,), width=max(1, int(S * 0.013)))

    # Hour dots at 12/3/6/9
    dot_r   = max(2, int(S * 0.02))
    dot_off = int(sun_r * 0.93)
    for ang_deg in [0, 90, 180, 270]:
        ang = math.radians(ang_deg - 90)
        dx = cx + dot_off * math.cos(ang)
        dy = cy + dot_off * math.sin(ang)
        d.ellipse([dx-dot_r, dy-dot_r, dx+dot_r, dy+dot_r], fill=RING + (255,))

    # Pivot slightly below center for visual balance
    piv_y = cy + int(S * 0.02)

    # Hour hand (~10 o'clock)
    hour_len = int(sun_r * 0.68)
    hour_ang = math.radians(-120)
    hx = cx + hour_len * math.cos(hour_ang)
    hy = piv_y + hour_len * math.sin(hour_ang)
    hw = max(2, int(S * 0.043))
    d.line([(cx, piv_y), (hx, hy)], fill=HAND + (255,), width=hw)

    # Minute hand (~2 o'clock)
    min_len = int(sun_r * 0.82)
    min_ang = math.radians(-30)
    mx = cx + min_len * math.cos(min_ang)
    my = piv_y + min_len * math.sin(min_ang)
    mw = max(1, int(S * 0.029))
    d.line([(cx, piv_y), (mx, my)], fill=HAND + (255,), width=mw)

    # Center boss
    boss_r = max(3, int(S * 0.043))
    d.ellipse([cx-boss_r, piv_y-boss_r, cx+boss_r, piv_y+boss_r], fill=HAND + (255,))
    inner_r = max(1, int(boss_r * 0.45))
    d.ellipse([cx-inner_r, piv_y-inner_r, cx+inner_r, piv_y+inner_r], fill=GOLD + (255,))

    return img

base = os.path.join("android", "app", "src", "main", "res")
for folder, size in SIZES.items():
    out_dir = os.path.join(base, folder)
    os.makedirs(out_dir, exist_ok=True)
    img = draw_icon(size)
    img.save(os.path.join(out_dir, "ic_launcher.png"))
    img.save(os.path.join(out_dir, "ic_launcher_round.png"))
    print(f"Saved {folder} ({size}px)")

img512 = draw_icon(512)
img512.save("playstore_icon.png")
print("Saved playstore_icon.png")
print("All done!")