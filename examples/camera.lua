-- Shows the picture of a camera on the screen and looks around with it
local gpu = peripheral.find("tm_gpu") or error("No GPU attached", 0)
local camera = peripheral.find("tm_camera") or error("No camera attached", 0)
gpu.refreshSize()
gpu.setSize(32)
local w, h = gpu.getSize()
if w == 0 then error("No monitor attached to the GPU", 0) end
-- Every pixel of the picture covers scale x scale pixels of the screen, smaller pictures are faster
local scale = math.max(1, math.ceil(math.max(w, h) / 128))
local pw, ph = math.floor(w / scale), math.floor(h / scale)

gpu.fill(0)
local time = 0
while true do
    camera.setRotation(math.sin(time) * 45, 0)
    gpu.drawBuffer(1, 1, pw, scale, camera.takePicture(pw, ph, 70))
    gpu.sync()
    time = time + 0.1
    sleep(0.05)
end
