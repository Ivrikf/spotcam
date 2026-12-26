# Spotcam design language: candy pixels

Glossy pixel buttons you want to press. All sprites are our own and are drawn by `art/draw_ui.py`. Change them there, not by hand.

- **Buttons:** dark navy outline, rounded corners, a light top half, one slanted shine on the left, two unmatched white glints and a thick darker bottom. Hover is brighter. Pressed drops the face by 2 pixels.
- **A colour is a meaning:** blue = aim, green = place or save, pink / lavender = am I in the picture, red = remove, orange = done and everything being dragged, lavender = calm (cancel, the window's frame).
- **Panel:** deep indigo, so the colours pop.
- **Text and icons:** the game's own font in white with a dark shadow of the button's colour. 9-pixel icons beside every label.
- **The picture is the hero:** its frame is thin and lavender. Orange knobs show up only while editing.
- **Pixels:** one art pixel is one GUI pixel, like the rest of the game. Never scaled or rotated.
- **Screens:** one bar, never a scrolling settings page.
