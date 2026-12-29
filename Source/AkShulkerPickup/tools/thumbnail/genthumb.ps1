# Ak Shulker Picker: thumbnail for the mod's download page (1280x720 PNG).
# The mod icon (pixel art) scaled up without smoothing, the title, a panel (picked-up ores fly into the shulker box)
# and the main features, on a mine (stone) background. Same layout as AK Trade Expansion's thumbnail.
# Uses the Japanese font BIZ UDGothic that comes with Windows. Run with PowerShell 7 (pwsh): Windows PowerShell 5 garbles the Japanese text.
# Usage (in Source/AkShulkerPickup): pwsh tools/thumbnail/genthumb.ps1 [output.png] [version]
param(
    [string]$Out = "../../Docs/release/thumbnail.png",
    [string]$Version = ""
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)   # Source/AkShulkerPickup
if (-not $Version) {
    $m = [regex]::Match((Get-Content (Join-Path $root 'gradle.properties') -Raw), '(?m)^version=(\S+)')
    $Version = $m.Groups[1].Value
}
$W = 1280; $H = 720
$bmp = New-Object System.Drawing.Bitmap $W, $H
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'
$g.TextRenderingHint = 'AntiAliasGridFit'
function Color([string]$hex, [int]$a = 255) {
    $c = [System.Drawing.ColorTranslator]::FromHtml($hex)
    return [System.Drawing.Color]::FromArgb($a, $c.R, $c.G, $c.B)
}
function Brush([string]$hex, [int]$a = 255) { New-Object System.Drawing.SolidBrush (Color $hex $a) }
$family = 'BIZ UDGothic'

# --- mine background: a stone wall of 40 px blocks (fixed pattern), lit from the middle ---
$g.SmoothingMode = 'None'
$B = 40
$rand = New-Object System.Random 26
for ($x = 0; $x -lt $W; $x += $B) {
    for ($y = 0; $y -lt $H; $y += $B) {
        $base = if ($y -ge 560) { @(0x3A, 0x3A, 0x42) } else { @(0x6E, 0x6E, 0x72) }   # deepslate floor, stone wall
        $v = $rand.Next(-8, 9)
        $g.FillRectangle((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb($base[0] + $v, $base[1] + $v, $base[2] + $v))), $x, $y, $B, $B)
        # a few darker specks per block
        for ($k = 0; $k -lt 3; $k++) {
            $sx = $x + $rand.Next(0, 5) * 8; $sy = $y + $rand.Next(0, 5) * 8
            $g.FillRectangle((Brush '#000000' 28), $sx, $sy, 8, 8)
        }
    }
}
# some ore blocks in the wall (colored specks), kept away from the text
$ores = @{ 'coal' = '#1E1E1E'; 'iron' = '#D8AF93'; 'copper' = '#E07A4A'; 'gold' = '#FCEE4B'; 'redstone' = '#FF2A2A'; 'lapis' = '#2F57C9'; 'diamond' = '#5DECF5' }
function Ore([int]$x, [int]$y, [string]$col, [int]$s) {
    foreach ($p in @(@(1, 1), @(3, 0), @(0, 3), @(2, 2), @(4, 3), @(1, 4), @(3, 4))) {
        $g.FillRectangle((Brush $col), $x + $p[0] * $s, $y + $p[1] * $s, $s, $s)
    }
}
foreach ($o in @(@(40, 40, 'gold'), @(1200, 40, 'redstone'), @(40, 440, 'lapis'), @(1200, 480, 'iron'), @(520, 40, 'copper'))) {
    Ore $o[0] $o[1] $ores[$o[2]] 8
}
# soft light in the middle and darker edges
$g.SmoothingMode = 'AntiAlias'
$vign = New-Object System.Drawing.Drawing2D.GraphicsPath
$vign.AddEllipse(-200, -160, $W + 400, $H + 320)
$pb = New-Object System.Drawing.Drawing2D.PathGradientBrush $vign
$pb.CenterColor = [System.Drawing.Color]::FromArgb(0, 0, 0, 0)
$pb.SurroundColors = @([System.Drawing.Color]::FromArgb(170, 0, 0, 0))
$g.FillRectangle($pb, 0, 0, $W, $H)

# --- the mod icon, big and sharp, on a soft purple glow ---
$glow = New-Object System.Drawing.Drawing2D.GraphicsPath
$glow.AddEllipse(-10, 40, 610, 600)
$gb = New-Object System.Drawing.Drawing2D.PathGradientBrush $glow
$gb.CenterColor = [System.Drawing.Color]::FromArgb(150, 0xC9, 0xA3, 0xE8)
$gb.SurroundColors = @([System.Drawing.Color]::FromArgb(0, 0xC9, 0xA3, 0xE8))
$g.FillPath($gb, $glow)
$icon = [System.Drawing.Image]::FromFile((Join-Path $root 'src/main/resources/assets/ak_shulker_picker/icon.png'))
$g.InterpolationMode = 'NearestNeighbor'
$g.PixelOffsetMode = 'Half'
$g.FillEllipse((Brush '#000000' 90), 80, 548, 430, 40)
$g.DrawImage($icon, 70, 120, 448, 448)
$g.PixelOffsetMode = 'Default'
$g.InterpolationMode = 'HighQualityBicubic'

function OutlinedText([string]$text, [float]$size, [string]$style, [float]$x, [float]$y, [string]$fill, [string]$outline, [float]$width) {
    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    $font = New-Object System.Drawing.FontFamily $family
    $path.AddString($text, $font, [int][System.Drawing.FontStyle]::$style, $size, (New-Object System.Drawing.PointF $x, $y), [System.Drawing.StringFormat]::GenericTypographic)
    $pen = New-Object System.Drawing.Pen (Color $outline), $width
    $pen.LineJoin = 'Round'
    $g.DrawPath($pen, $path)
    $g.FillPath((Brush $fill), $path)
}
OutlinedText 'Ak Shulker Picker' 74 'Bold' 562 124 '#FFFFFF' '#1E1028' 12
OutlinedText '拾ったアイテムをシュルカーへ直接しまう' 34 'Bold' 566 226 '#E6C8FF' '#1E1028' 9

# --- panel: ores fly from the ground into the shulker box ---
$px0 = 566; $py0 = 296; $pw = 670; $ph = 160
$g.FillRectangle((Brush '#160C1E' 215), $px0, $py0, $pw, $ph)
$g.DrawRectangle((New-Object System.Drawing.Pen (Color '#B58BE0'), 3), $px0, $py0, $pw, $ph)
$g.SmoothingMode = 'None'
# dropped items (small ore blocks, bobbing)
$items = @(@('coal', 0), @('iron', -14), @('copper', 6), @('gold', -8), @('redstone', 10), @('diamond', -16))
for ($i = 0; $i -lt $items.Count; $i++) {
    $ix = $px0 + 26 + $i * 58; $iy = $py0 + 58 + $items[$i][1]
    $g.FillRectangle((Brush '#7A7A7E'), $ix, $iy, 44, 44)
    $g.FillRectangle((Brush '#000000' 60), $ix, $iy + 36, 44, 8)
    Ore ($ix + 4) ($iy + 2) $ores[$items[$i][0]] 7
}
# the shulker box (purple, lid on top) on the right
$sx = $px0 + 520; $sy = $py0 + 28
$g.FillRectangle((Brush '#2A1236'), $sx - 6, $sy - 6, 124, 116)
$g.FillRectangle((Brush '#8E5BB8'), $sx, $sy + 40, 112, 64)
$g.FillRectangle((Brush '#A879CF'), $sx, $sy, 112, 44)
$g.FillRectangle((Brush '#6E3F96'), $sx, $sy + 40, 112, 8)
$g.FillRectangle((Brush '#C9A3E8'), $sx + 8, $sy + 6, 96, 8)
$g.FillRectangle((Brush '#4CF04C'), $sx + 46, $sy + 64, 20, 20)
$g.SmoothingMode = 'AntiAlias'
$arrow = New-Object System.Drawing.Pen (Color '#E6C8FF'), 8
$arrow.EndCap = 'ArrowAnchor'
$g.DrawLine($arrow, $px0 + 386, $py0 + 80, $px0 + 498, $py0 + 80)
$small = New-Object System.Drawing.Font $family, 20, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
$g.DrawString('拾ったアイテム（フィルターで選べる）', $small, (Brush '#E6C8FF'), $px0 + 22, $py0 + 120)
$g.DrawString('インベントリは空のまま', $small, (Brush '#9CF09C'), $px0 + 412, $py0 + 120)

# --- feature chips ---
$chips = @('フィルター9種類・タグ', '満杯なら自動で入れ替え', 'ツール5種で一括破壊', 'クワで収穫と植え直し')
$chipFont = New-Object System.Drawing.Font $family, 24, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
$cx = 566; $cy = 478
foreach ($t in $chips) {
    $size = $g.MeasureString($t, $chipFont)
    $cw = [int]$size.Width + 24
    if ($cx + $cw -gt $W - 30) { $cx = 566; $cy += 48 }
    $g.FillRectangle((Brush '#1E1028' 225), $cx, $cy, $cw, 40)
    $g.DrawRectangle((New-Object System.Drawing.Pen (Color '#B58BE0'), 2), $cx, $cy, $cw, 40)
    $g.DrawString($t, $chipFont, (Brush '#FFFFFF'), $cx + 12, $cy + 7)
    $cx += $cw + 12
}

# --- footer: version / environment ---
$foot = New-Object System.Drawing.Font $family, 26, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
$text = "Minecraft Java Edition 26.4.1  /  Fabric      v$Version"
$fw = $g.MeasureString($text, $foot).Width
$g.FillRectangle((Brush '#000000' 160), 0, $H - 56, $W, 56)
$g.DrawString($text, $foot, (Brush '#FFFFFF'), $W - $fw - 30, $H - 44)

$outPath = if ([System.IO.Path]::IsPathRooted($Out)) { $Out } else { Join-Path $root $Out }
$bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
$g.Dispose(); $bmp.Dispose(); $icon.Dispose()
Write-Host "thumbnail -> $outPath (v$Version)"
