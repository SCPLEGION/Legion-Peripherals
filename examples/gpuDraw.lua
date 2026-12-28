-- Draws on the screen where the player clicks, sneak or use the right mouse button for a small dot
-- Works with the bare hand, the Laser Pointer and the Keyboard. Press T to exit.
local gpu = peripheral.find("tm_gpu") or error("No GPU attached", 0)
gpu.refreshSize()
gpu.fill(0x202020)
gpu.sync()
while true do
    local e, p, x, y, param = os.pullEvent()
    if e == "key_up" and p == keys.t then
        break
    end
    local small
    if e == "tm_monitor_touch" then
        small = param -- is the player sneaking
    elseif e == "tm_monitor_mouse_click" or e == "tm_monitor_mouse_drag" then
        small = param == 2 -- mouse button
    end
    if small ~= nil then
        if small then
            gpu.filledRectangle(x, y, 1, 1, 0x666666)
        else
            gpu.filledRectangle(x - 1, y - 1, 3, 3, 0xFFFFFF)
        end
        gpu.sync()
    end
end
