-- Look around using the mouse: open the Keyboard and press the mouse lock key (Right Control by default)
local gpu = peripheral.find("tm_gpu") or error("No GPU attached", 0)
gpu.refreshSize()
gpu.setSize(64)
local w, h = gpu.getSize()
if w == 0 then error("No monitor attached to the GPU", 0) end
local gl = gpu.createWindow3D(1, 1, w, h)
gl.glFrustum(90, 0.1, 100)
local yaw, pitch, dist = 0, 0, 5

local function draw()
    gl.clear()
    for i = 0, 7 do
        gl.glLoadIdentity()
        gl.glRotate(pitch, 1, 0, 0)
        gl.glRotate(i * 45 - yaw, 0, 1, 0)
        gl.glTranslate(0, 0, dist)
        gl.glColor(255, i * 30, 255 - i * 30)
        gl.glBegin()
        gl.glVertex(-1, 1, 0)
        gl.glVertex(1, 1, 0)
        gl.glVertex(0, -1, 0)
        gl.glEnd()
    end
    gl.render()
    gl.sync()
    gpu.sync()
end

while true do
    draw()
    local e, _, a, b = os.pullEvent()
    if e == "tm_keyboard_mouse_move" then
        yaw = yaw + a * 0.2
        pitch = math.max(-80, math.min(80, pitch + b * 0.2))
    elseif e == "tm_keyboard_mouse_scroll" then
        dist = math.max(1, dist + a)
    end
end
