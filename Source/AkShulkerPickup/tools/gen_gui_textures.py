"""GUI テクスチャを作るスクリプト（設計書 4.6・4.6.5・4.7）。

画面の配置を変えたら、ShulkerPickerMenu、PickerContentsMenu、ItemListPanel の定数と、このファイルの定数をそろえてから実行する。
外部ライブラリは使わない（標準ライブラリだけで PNG を書く）。

    python tools/gen_gui_textures.py
"""
import os
import struct
import zlib

TEXTURE_SIZE = 256

TRANSPARENT = (0, 0, 0, 0)
BLACK = (0x00, 0x00, 0x00, 0xFF)
WHITE = (0xFF, 0xFF, 0xFF, 0xFF)
PANEL = (0xC6, 0xC6, 0xC6, 0xFF)
SHADOW = (0x55, 0x55, 0x55, 0xFF)
SLOT_DARK = (0x37, 0x37, 0x37, 0xFF)
SLOT_INSIDE = (0x8B, 0x8B, 0x8B, 0xFF)

# 共通（ShulkerPickerMenu / PickerContentsMenu と合わせる）
IMAGE_WIDTH = 194
SLOT_LEFT = 16  # スロットの列の左端（アイテムの位置）

# 設定画面（ShulkerPickerMenu）
SETTINGS_HEIGHT = 228
REGISTER_X, REGISTER_Y = 21, 24  # 登録スロットのアイテムの位置
REGISTER_FRAME = 26  # 登録スロットの枠の大きさ
FILTER_Y = 112
SETTINGS_INVENTORY_Y = 146

# 中身画面（PickerContentsMenu）
CONTENTS_HEIGHT = 179
CONTENTS_Y = 27
CONTENTS_INVENTORY_Y = 97

# アイテム一覧（ItemListPanel）
LIST_HEIGHT = 200
LIST_GRID_Y = 46
LIST_ROWS = 7


class Canvas:
    def __init__(self, size):
        self.size = size
        self.pixels = [[TRANSPARENT] * size for _ in range(size)]

    def set(self, x, y, color):
        self.pixels[y][x] = color

    def fill(self, x0, y0, x1, y1, color):
        """x0〜x1-1、y0〜y1-1 を塗る。"""
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.pixels[y][x] = color

    def panel(self, width, height):
        """バニラのコンテナ画面と同じ、角の丸い背景。"""
        w, h = width, height
        self.fill(0, 0, w, h, PANEL)
        # 外側の黒い縁
        self.fill(2, 0, w - 3, 1, BLACK)
        self.fill(3, h - 1, w - 2, h, BLACK)
        self.fill(0, 2, 1, h - 3, BLACK)
        self.fill(w - 1, 3, w, h - 2, BLACK)
        # 白いハイライト（上と左、2px）
        self.fill(2, 1, w - 3, 3, WHITE)
        self.fill(1, 2, 3, h - 3, WHITE)
        # 影（下と右、2px）
        self.fill(3, h - 3, w - 2, h - 1, SHADOW)
        self.fill(w - 3, 3, w - 1, h - 2, SHADOW)
        # 角
        for (x, y) in [(0, 0), (1, 0), (0, 1), (w - 3, 0), (w - 2, 0), (w - 1, 0), (w - 1, 1),
                       (0, h - 3), (0, h - 2), (0, h - 1), (1, h - 1),
                       (w - 2, h - 1), (w - 1, h - 1), (w - 1, h - 2)]:
            self.set(x, y, TRANSPARENT)
        for (x, y) in [(1, 1), (w - 3, 1), (w - 2, 1), (w - 2, 2), (w - 1, 2), (1, h - 3), (1, h - 2), (2, h - 2),
                       (2, h - 1), (w - 2, h - 2)]:
            self.set(x, y, BLACK)
        for (x, y) in [(w - 2, h - 3), (w - 3, h - 2)]:
            self.set(x, y, SHADOW)
        self.set(3, 3, WHITE)
        self.set(w - 3, 2, PANEL)
        self.set(w - 4, 2, WHITE)
        self.set(2, h - 3, PANEL)
        self.set(w - 4, h - 4, SHADOW)

    def slot(self, x, y, size=18):
        """スロットの枠。(x, y) は枠の左上（アイテムの位置から 1 引いた所）。"""
        self.fill(x, y, x + size, y + size, SLOT_INSIDE)
        self.fill(x, y, x + size - 1, y + 1, SLOT_DARK)
        self.fill(x, y, x + 1, y + size - 1, SLOT_DARK)
        self.fill(x + 1, y + size - 1, x + size, y + size, WHITE)
        self.fill(x + size - 1, y + 1, x + size, y + size, WHITE)

    def slot_row(self, item_x, item_y, count=9):
        for i in range(count):
            self.slot(item_x - 1 + i * 18, item_y - 1)

    def player_inventory(self, item_x, item_y):
        for row in range(3):
            self.slot_row(item_x, item_y + row * 18)
        self.slot_row(item_x, item_y + 58)

    def write_png(self, path):
        raw = b''.join(b'\x00' + b''.join(bytes(p) for p in row) for row in self.pixels)

        def chunk(kind, body):
            return struct.pack('>I', len(body)) + kind + body + struct.pack('>I', zlib.crc32(kind + body) & 0xFFFFFFFF)

        header = struct.pack('>IIBBBBB', self.size, self.size, 8, 6, 0, 0, 0)
        data = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', header) + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b'')
        with open(path, 'wb') as f:
            f.write(data)


def settings_texture():
    c = Canvas(TEXTURE_SIZE)
    c.panel(IMAGE_WIDTH, SETTINGS_HEIGHT)
    offset = (REGISTER_FRAME - 16) // 2
    c.slot(REGISTER_X - offset, REGISTER_Y - offset, REGISTER_FRAME)
    c.slot_row(SLOT_LEFT, FILTER_Y)
    c.player_inventory(SLOT_LEFT, SETTINGS_INVENTORY_Y)
    return c


def contents_texture():
    c = Canvas(TEXTURE_SIZE)
    c.panel(IMAGE_WIDTH, CONTENTS_HEIGHT)
    for row in range(3):
        c.slot_row(SLOT_LEFT, CONTENTS_Y + row * 18)
    c.player_inventory(SLOT_LEFT, CONTENTS_INVENTORY_Y)
    return c


def item_list_texture():
    c = Canvas(TEXTURE_SIZE)
    c.panel(IMAGE_WIDTH, LIST_HEIGHT)
    for row in range(LIST_ROWS):
        c.slot_row(SLOT_LEFT, LIST_GRID_Y + row * 18)
    return c


def main():
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    out = os.path.join(root, 'src', 'main', 'resources', 'assets', 'ak_shulker_picker', 'textures', 'gui', 'container')
    settings_texture().write_png(os.path.join(out, 'shulker_picker.png'))
    contents_texture().write_png(os.path.join(out, 'picker_contents.png'))
    item_list_texture().write_png(os.path.join(out, 'item_list.png'))
    print('wrote', out)


if __name__ == '__main__':
    main()
