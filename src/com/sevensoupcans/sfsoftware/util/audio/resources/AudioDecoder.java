package com.sevensoupcans.sfsoftware.util.audio.resources;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

import com.sevensoupcans.sfsoftware.util.MathUtils;

public final class AudioDecoder
{
	private AudioDecoder()
	{
	}

	public static PcmData decodeWav(InputStream input) throws IOException
	{
		try (AudioInputStream source = AudioSystem.getAudioInputStream(input))
		{
			AudioFormat sourceFormat = source.getFormat();
			int channels = sourceFormat.getChannels();
			
			if(!(MathUtils.inRange(channels, 1, 2)))
				throw new IOException("Only mono and stereo WAV files are currently supported.");

			AudioFormat targetFormat = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,	sourceFormat.getSampleRate(),
					16,	channels, channels * 2,	sourceFormat.getSampleRate(), false);

			if (isCompatible(sourceFormat, targetFormat))
				return readPcm(source, channels, targetFormat);

			if (!AudioSystem.isConversionSupported(targetFormat, sourceFormat))
				throw new IOException("Unsupported WAV format: " + sourceFormat);

			try (AudioInputStream converted = AudioSystem.getAudioInputStream(targetFormat, source))
			{
				return readPcm(converted, channels, targetFormat);
			}
		}
		catch (UnsupportedAudioFileException e)
		{
			throw new IOException("Unsupported WAV audio file.", e);
		}
	}
	
	private static boolean isCompatible(AudioFormat source, AudioFormat target)
	{
		return source.getEncoding().equals(target.getEncoding()) && source.getSampleSizeInBits() == 16
			&& source.getChannels() == target.getChannels()	&& source.getFrameSize() == target.getFrameSize()
			&& !source.isBigEndian();
	}
	
	private static PcmData readPcm(AudioInputStream stream,	int channels, AudioFormat format) throws IOException
	{
		try (ByteArrayOutputStream output = new ByteArrayOutputStream())
		{
			byte[] chunk = new byte[8192];
			int bytesRead;
		
			while ((bytesRead = stream.read(chunk)) != -1)
				output.write(chunk, 0, bytesRead);
		
			return new PcmData(output.toByteArray(), channels, (int) format.getSampleRate());
		}
	}
}
