#!/usr/bin/env python3
"""Puts the README screenshots in a device frame. Needs Pillow.

Feed it raw captures (status bar cropped off), never an already framed file:

    frame.py shot.png shot.webp                  one framed screenshot
    frame.py --hero tablet.png phone.png hero.webp   a tablet with a phone in front
"""
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter

BEZEL = (22, 19, 15, 255)
# Keeps the dark bezel visible on GitHub's dark background.
RIM = (120, 120, 120, 150)
MARGIN = 48


def rounded_mask(size, radius):
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), radius, fill=255)
    return mask


def frame(shot):
    shot = shot.convert("RGBA")
    short_side = min(shot.size)
    bezel = round(short_side * 0.016)
    screen_radius = round(short_side * 0.035)
    body_size = (shot.width + 2 * bezel, shot.height + 2 * bezel)
    body_radius = screen_radius + bezel

    body = Image.new("RGBA", body_size, (0, 0, 0, 0))
    ImageDraw.Draw(body).rounded_rectangle(
        (0, 0, body_size[0] - 1, body_size[1] - 1), body_radius, fill=BEZEL, outline=RIM, width=2,
    )
    shot.putalpha(ImageChops.multiply(shot.getchannel("A"), rounded_mask(shot.size, screen_radius)))
    body.alpha_composite(shot, (bezel, bezel))

    canvas_size = (body_size[0] + 2 * MARGIN, body_size[1] + 2 * MARGIN)
    shadow = Image.new("RGBA", canvas_size, (0, 0, 0, 0))
    shadow.paste((0, 0, 0, 90), (MARGIN, MARGIN + 14), rounded_mask(body_size, body_radius))
    canvas = shadow.filter(ImageFilter.GaussianBlur(20))
    canvas.alpha_composite(body, (MARGIN, MARGIN))
    return canvas


def hero(tablet_shot, phone_shot):
    tablet = frame(tablet_shot)
    phone = frame(phone_shot)
    phone_height = round(tablet.height * 0.72)
    phone = phone.resize((round(phone.width * phone_height / phone.height), phone_height), Image.LANCZOS)

    overhang = round(phone.height * 0.14)
    canvas = Image.new("RGBA", (tablet.width + round(phone.width * 0.28), tablet.height + overhang), (0, 0, 0, 0))
    canvas.alpha_composite(tablet, (0, 0))
    canvas.alpha_composite(phone, (canvas.width - phone.width, canvas.height - phone.height))
    return canvas


def save(image, path, width=None):
    if width:
        image = image.resize((width, round(image.height * width / image.width)), Image.LANCZOS)
    image.save(path, "WEBP", quality=86, method=6)


if __name__ == "__main__":
    args = sys.argv[1:]
    if args[0] == "--hero":
        save(hero(Image.open(args[1]), Image.open(args[2])), args[3], width=1600)
    else:
        save(frame(Image.open(args[0])), args[1])
