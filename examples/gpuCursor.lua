-- Draws a pixel on the screen where the player clicks
-- Shows the cursor when using the Keyboard peripheral
local gpu = peripheral.find("tm_gpu") or error("No GPU attached", 0)
gpu.refreshSize()
gpu.setSize(16)
gpu.fill()
gpu.sync()
local w, h = gpu.getSize()
local drawW = gpu.createWindow(1, 1, w, h)
local size = 3
while true do
    local e, p, x, y, s = os.pullEvent()
    if e == "key_up" and p == keys.t then
        break
    end
    if e == "tm_monitor_touch" then
        if s then
            drawW.filledRectangle(x, y, 1, 1, 0x666666)
        else
            drawW.filledRectangle(x - math.floor(size / 2), y - math.floor(size / 2), size, size, 0xFFFFFF)
        end
        drawW.sync()
        gpu.sync()
    elseif e == "tm_monitor_mouse_click" or e == "tm_monitor_mouse_drag" then
        if s == 2 then
            drawW.filledRectangle(x, y, 1, 1, 0x666666)
        else
            drawW.filledRectangle(x - math.floor(size / 2), y - math.floor(size / 2), size, size, 0xFFFFFF)
        end
        drawW.sync()
        gpu.sync()
    elseif e == "tm_monitor_mouse_scroll" then
        size = math.max(1, size - s * 2)
        gpu.fill()
        drawW.sync()
        gpu.filledRectangle(x - math.floor(size / 2), y - math.floor(size / 2), size, size, 0xFF0000)
        gpu.sync()
    elseif e == "tm_monitor_mouse_move" then
        gpu.fill()
        drawW.sync()
        gpu.filledRectangle(x - math.floor(size / 2), y - math.floor(size / 2), size, size, 0xFF0000)
        gpu.sync()
    end
end
