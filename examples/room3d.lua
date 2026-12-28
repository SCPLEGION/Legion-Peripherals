-- Walls of monitors connected at the corners show the same world in their own direction.
-- Build the monitors on the inside of a room, the walls touch diagonally at the corners.
local gpu = peripheral.find("tm_gpu") or error("No GPU attached", 0)
gpu.setWrapCorners(true)
gpu.refreshSize()
gpu.setSize(64)
local w, h = gpu.getSize()
if w == 0 then error("No monitor attached to the GPU", 0) end
local _, _, _, _, size = gpu.getSize()

-- How much the player has to turn to look at a wall facing in this direction
local angles = { south = 0, west = 90, north = 180, east = 270 }
local views = {}
for _, wall in ipairs(gpu.getWalls()) do
    local gl = gpu.createWindow3D((wall.column - 1) * size + 1, 1, wall.columns * size, h)
    gl.glFrustum(90, 0.1, 100)
    views[#views + 1] = { gl = gl, angle = angles[wall.facing] or 0 }
end

-- A ring of colored signs around the viewer
local signs = {}
for i = 0, 11 do
    signs[#signs + 1] = { angle = i * 30, color = colors.packRGB(i % 3 / 2, i % 4 / 3, 1 - i % 5 / 4) }
end

local rot = 0
while true do
    for _, view in ipairs(views) do
        local gl = view.gl
        gl.clear()
        for _, sign in ipairs(signs) do
            gl.glLoadIdentity()
            gl.glRotate(sign.angle + rot - view.angle, 0, 1, 0)
            gl.glTranslate(0, 0, 4)
            gl.glColor(sign.color)
            gl.glBegin()
            for _, v in ipairs({ { -0.7, -1 }, { -0.7, 1 }, { 0.7, 1 }, { -0.7, -1 }, { 0.7, 1 }, { 0.7, -1 } }) do
                gl.glVertex(v[1], v[2], 0)
            end
            gl.glEnd()
        end
        gl.render()
        gl.sync()
    end
    gpu.sync()
    rot = rot + 2
    sleep(0.05)
end
