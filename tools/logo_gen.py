from PIL import Image, ImageDraw, ImageFont, ImageFilter
from pathlib import Path
import math

OUT = Path("assets")
OUT.mkdir(exist_ok=True)
S = 1024
base = Image.new("RGBA", (S, S), (0, 0, 0, 0))

# Soft luminous halo
glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
gd = ImageDraw.Draw(glow)
gd.ellipse((140, 120, 884, 864), fill=(40, 220, 245, 90))
glow = glow.filter(ImageFilter.GaussianBlur(85))
base.alpha_composite(glow)

# Rounded dark glass tile
tile = Image.new("RGBA", (S, S), (0, 0, 0, 0))
td = ImageDraw.Draw(tile)
td.rounded_rectangle((92, 72, 932, 912), radius=220, fill=(8, 15, 30, 250),
                     outline=(69, 220, 244, 230), width=12)
td.rounded_rectangle((112, 92, 912, 892), radius=202, outline=(130, 105, 255, 130), width=5)
base.alpha_composite(tile)

# Air-drawn orbit stroke with gradient
layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
ld = ImageDraw.Draw(layer)
points = []
for i in range(181):
    t = i / 180
    x = 205 + 615*t
    y = 520 - 165*math.sin(t*math.pi*1.35) + 35*math.sin(t*math.pi*3)
    points.append((int(x), int(y)))
for i in range(len(points)-1):
    f = i/(len(points)-1)
    col = (int(45+95*f), int(225-75*f), int(250), 255)
    ld.line([points[i], points[i+1]], fill=col, width=19)
layer = layer.filter(ImageFilter.GaussianBlur(1.2))
base.alpha_composite(layer)

# Stylized fingertip / pen nib
pen = Image.new("RGBA", (S, S), (0, 0, 0, 0))
pd = ImageDraw.Draw(pen)
pd.rounded_rectangle((445, 220, 574, 520), radius=62, fill=(231, 248, 255, 255),
                     outline=(55, 226, 245, 255), width=12)
pd.ellipse((445, 190, 574, 320), fill=(55, 226, 245, 255))
pd.ellipse((468, 211, 551, 293), fill=(240, 252, 255, 255))
pd.rounded_rectangle((474, 330, 545, 486), radius=30, fill=(19, 42, 66, 255))
base.alpha_composite(pen)

# Small sparkles
d = ImageDraw.Draw(base)
for x,y,r in [(245,300,13),(770,340,11),(760,675,8),(290,690,9)]:
    d.line((x-r*2,y,x+r*2,y), fill=(190,250,255,235), width=5)
    d.line((x,y-r*2,x,y+r*2), fill=(190,250,255,235), width=5)

# Wordmark inside the icon, using available system font fallback
font_candidates = [
    "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
    "/usr/share/fonts/truetype/liberation2/LiberationSans-Bold.ttf"
]
font = None
for candidate in font_candidates:
    try:
        font = ImageFont.truetype(candidate, 104)
        break
    except OSError:
        pass
if font is None:
    font = ImageFont.load_default()
word = "ZAIR"
bbox = d.textbbox((0,0), word, font=font, stroke_width=1)
tw = bbox[2]-bbox[0]
d.text(((S-tw)//2, 690), word, font=font, fill=(239,249,255,255),
       stroke_width=1, stroke_fill=(53,228,242,180))

base.save(OUT / "zair_icon.png")
base.save(OUT / "zair_logo.png")
print("Generated assets/zair_icon.png and assets/zair_logo.png")
