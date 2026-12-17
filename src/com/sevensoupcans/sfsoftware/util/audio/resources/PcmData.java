package com.sevensoupcans.sfsoftware.util.audio.resources;

import java.util.HashMap;

import org.lwjgl.openal.AL10;

public final class PcmData
{
	private enum Format
	{
		STEREO(2, AL10.AL_FORMAT_STEREO16),
		MONO(1, AL10.AL_FORMAT_MONO16);
		
		final int channels;
		final int openAlFormat;
		
		Format(int channels, int openAlFormat)
		{
			this.channels = channels;
			this.openAlFormat = openAlFormat;
		}
		
		private static final HashMap<Integer, Format> LOOKUP = new HashMap<>();
		
		static
		{
			for (Format format : Format.values()) 
	           LOOKUP.put(format.channels, format);
		}
		
		public static Format fromChannelCount(int channels)
		{
			return LOOKUP.get(channels);
		}
	}
	
	private final byte[] data;
	private final int sampleRate;
	private final Format format;

	public PcmData(byte[] data, int channels, int sampleRate)
	{
		this.data = data;
		this.format = Format.fromChannelCount(channels);
		this.sampleRate = sampleRate;
	}
	
	public int getChannelCount()
	{
		return this.format.channels;
	}
	
	public byte[] getData()
	{
		return this.data;
	}
	
	public int getOpenAlFormat()
	{
		return this.format.openAlFormat;
	}
	
	public int getSampleRate()
	{
		return this.sampleRate;
	}
}