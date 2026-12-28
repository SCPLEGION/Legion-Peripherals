-- Create an image with the cube
local tris = {
    -- SOUTH
    { 0.0, 0.0, 0.0,    0.0, 1.0, 0.0,    1.0, 1.0, 0.0 },
    { 0.0, 0.0, 0.0,    1.0, 1.0, 0.0,    1.0, 0.0, 0.0 },
    -- NORTH                                                     
    { 1.0, 0.0, 1.0,    1.0, 1.0, 1.0,    0.0, 1.0, 1.0 },
    { 1.0, 0.0, 1.0,    0.0, 1.0, 1.0,    0.0, 0.0, 1.0 },
    -- EAST                                                      
    { 1.0, 0.0, 0.0,    1.0, 1.0, 0.0,    1.0, 1.0, 1.0 },
    { 1.0, 0.0, 0.0,    1.0, 1.0, 1.0,    1.0, 0.0, 1.0 },
    -- WEST                                                      
    { 0.0, 0.0, 1.0,    0.0, 1.0, 1.0,    0.0, 1.0, 0.0 },
    { 0.0, 0.0, 1.0,    0.0, 1.0, 0.0,    0.0, 0.0, 0.0 },
    -- TOP                                                       
    { 0.0, 1.0, 0.0,    0.0, 1.0, 1.0,    1.0, 1.0, 1.0 },
    { 0.0, 1.0, 0.0,    1.0, 1.0, 1.0,    1.0, 1.0, 0.0 },
    -- BOTTOM                                                    
    { 1.0, 0.0, 1.0,    0.0, 0.0, 1.0,    0.0, 0.0, 0.0 },
    { 1.0, 0.0, 1.0,    0.0, 0.0, 0.0,    1.0, 0.0, 0.0 },
}

local uvs = {
    -- SOUTH
    { 0.0, 0.0,    0.0, 1.0,    1.0, 1.0 },
    { 0.0, 0.0,    1.0, 1.0,    1.0, 0.0 },
    -- NORTH
    { 1.0, 0.0,    0.0, 0.0,    0.0, 1.0 },
    { 1.0, 0.0,    0.0, 1.0,    1.0, 1.0 },
    -- EAST
    { 1.0, 0.0,    0.0, 0.0,    0.0, 1.0 },
    { 1.0, 0.0,    0.0, 1.0,    1.0, 1.0 },
    -- WEST
    { 1.0, 0.0,    0.0, 0.0,    0.0, 1.0 },
    { 1.0, 0.0,    0.0, 1.0,    1.0, 1.0 },
    -- TOP
    { 0.0, 1.0,    0.0, 0.0,    1.0, 0.0 },
    { 0.0, 1.0,    1.0, 0.0,    1.0, 1.0 },
    -- BOTTOM
    { 0.0, 0.0,    0.0, 1.0,    1.0, 1.0 },
    { 0.0, 0.0,    1.0, 1.0,    1.0, 0.0 },
}

local gpu = peripheral.find("tm_gpu") or error("No GPU attached", 0)
local outImg = gpu.newImage(768, 320)
local gl = outImg.gpuDraw().createWindow3D(1, 1, 768, 320)
gl.glFrustum(90, 0.1, 1000)
gl.glDirLight(0, 0, -1)

local function loadImage(name)
    local file = assert(fs.open(fs.combine(fs.getDir(shell.getRunningProgram()), name), "rb"))
    local data = file.readAll()
    file.close()
    return gpu.decodeImage(data:byte(1, -1))
end

local image = loadImage("stone.png")
local texID = gl.glGenTextures()
gl.glBindTexture(texID)
gl.glTexImage(image.ref())
gl.glEnable(3553)

local rot = 35
gl.clear()
gl.glTranslate(0, 0, 2.2)
gl.glRotate(rot, 0, 1, 0)
gl.glRotate(rot, 0, 0, 1)
gl.glTranslate(-0.5, -0.5, -0.5)
gl.glColor(255, 255, 255)
gl.glBegin()
for k,v in pairs(tris) do
    local u = uvs[k]
    gl.glVertex(v[1], v[2], v[3])
    gl.glTexCoord(u[1], u[2])
    gl.glVertex(v[4], v[5], v[6])
    gl.glTexCoord(u[3], u[4])
    gl.glVertex(v[7], v[8], v[9])
    gl.glTexCoord(u[5], u[6])
end
gl.glEnd()
gl.render()
gl.sync()

local out = outImg.saveImage()
local file = assert(fs.open(fs.combine(fs.getDir(shell.getRunningProgram()), "image.png"), "wb"))
while out.available() > 0 do
    file.write(string.char(out.read(math.min(out.available(), 1024))))
end
file.close()
print("Saved image.png")
