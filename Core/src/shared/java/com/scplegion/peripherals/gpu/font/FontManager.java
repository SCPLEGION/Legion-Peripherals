package com.scplegion.peripherals.gpu.font;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.scplegion.peripherals.api.LuaException;
import com.scplegion.peripherals.gpu.font.Font.CustomFont;

public class FontManager {
	public static void init(){
		Font f = null;
		try{f = Font.load("ascii");}catch(Throwable e){
			e.printStackTrace();
			f = Font.MISSING;
		}
		if(f == null)throw new RuntimeException("Missing ascii.bin file from the mod JAR!! Please redownload the mod from Curseforge or Modrinth! DO NOT REPORT THIS!!");
		fonts.put("ascii", f);
		DEF = f;
	}

	public static Map<String, Font> fonts = new ConcurrentHashMap<>();
	public static Font DEF;

	public static Font getOrLoadFont(Map<String, CustomFont> internalFonts, String s) throws LuaException {
		Font f = fonts.get(s);
		if(f != null)return f.getFont(internalFonts);
		if(!s.matches("[a-z0-9_]+"))throw new LuaException("Font file not found");
		try{
			f = Font.load(s);
		}catch(Throwable e){
			throw new LuaException(e.getMessage());
		}
		if(f == null){
			throw new LuaException("Font file not found");
		}
		fonts.put(s, f);
		return f.getFont(internalFonts);
	}
}
