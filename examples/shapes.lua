-- Circles, arcs and transparent images
local gpu = peripheral.find("tm_gpu") or error("No GPU attached", 0)
gpu.refreshSize()
gpu.setSize(64)
local w, h = gpu.getSize()
if w == 0 then error("No monitor attached to the GPU", 0) end
gpu.fill(0x202020)
local r = math.floor(math.min(w, h) / 2) - 2
local cx, cy = math.floor(w / 2), math.floor(h / 2)
gpu.filledCircle(cx, cy, r, 0xFFCC4C4C)
gpu.circle(cx, cy, r, 0xFFFFFFFF)
-- Angles are in degrees, 0 points to the right and they increase clockwise
for i = 0, 5 do
    gpu.arc(cx, cy, r - 4 - i, -90, 180, 0xFFDEDE6C)
end
-- The fourth argument of drawImage enables transparency
local img = gpu.newImage(16, 16)
img.gpuDraw().fill(0x803366CC) -- half transparent blue
for i = 0, 2 do
    gpu.drawImage(cx - 20 + i * 12, cy - 20 + i * 12, img.ref(), true)
end
gpu.drawText(2, 2, "Shapes", 0xFF57A64E, 0xFF000000)
gpu.sync()
img.free()
