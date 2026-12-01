# Final mark: Keep. A coin settles into a cupped pocket: what you keep from each pay (D27).
# The same geometry feeds the Android vectors: app/.../drawable/ic_launcher_foreground.xml, ic_launcher_monochrome.xml,
# splash_icon.xml and splash_icon_animated.xml. Change it here, then copy the printed paths.
# Grid (256): coin r46 and pocket notch r60 share the centre (128,106), so the gap is an even 14 (about 1 px at 16 px).
# Pocket outer r90, ring 30 thick, tips flat at y106. Bounding box x38..218 y60..196, centred on (128,128).
POCKET = "M38,106 H68 A60,60 0 0 0 188,106 H218 A90,90 0 0 1 38,106 Z"
COIN = "M82,106 A46,46 0 1 0 174,106 A46,46 0 1 0 82,106 Z"
INDIGO, PALE, AMBER = "#424178", "#E2DFFF", "#FFB77D"  # launcher ink, mark and coin (D14 palette)

def svg(body, bg=None):
    tile = f'<rect width="256" height="256" rx="56" fill="{bg}"/>' if bg else ""
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256"><title>Worth</title>{tile}{body}</svg>\n'

if __name__ == "__main__":
    open("worth-mark.svg", "w").write(svg(f'<path fill="#000" d="{POCKET} {COIN}"/>'))
    open("worth-icon.svg", "w").write(svg(f'<path fill="{PALE}" d="{POCKET}"/><path fill="{AMBER}" d="{COIN}"/>', INDIGO))
    print("POCKET =", POCKET)
    print("COIN   =", COIN)
