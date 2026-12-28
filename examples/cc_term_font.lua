local termFont = {}

function termFont.upload(gpu, ctx)
    ctx = ctx or gpu
    local file = assert(fs.open(fs.combine(fs.getDir(shell.getRunningProgram()), "term_font.png"), "rb"))
    local data = file.readAll()
    file.close()
    local image = gpu.decodeImage(data:byte(1, -1))
    ctx.setFont("unicode_page_e0")
    ctx.clearChars()
    for i=1,255 do
        local x = (i % 16) * 8
        local y = math.floor(i / 16) * 11
        local charDt = {}
        for yy=1,10 do
            local col = 0
            for xx=1,6 do
                local r = colors.unpackRGB(image.getRGB(x + xx + 1, y + yy + 1))
                if r > 0.5 then
                    col = bit32.bor(col, bit32.lshift(1, xx - 1))
                end
            end
            table.insert(charDt, col)
        end
        for xx=1,6 do
            table.insert(charDt, 0)
        end
        ctx.addNewChar(string.char(i), 6, table.unpack(charDt))
    end
    image.free()
end

function termFont.test()
    local gpu = peripheral.find("tm_gpu")
    gpu.fill(0)
    termFont.upload(gpu)
    gpu.drawText(1, 1, "Hello World")
    gpu.sync()
end

return termFont
