package com.sevensoupcans.sfsoftware.util.audio;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

final class AudioDecoder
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
			if (channels != 1 && channels != 2)
				throw new IOException("Only mono and stereo WAV files are currently supported.");

			AudioFormat targetFormat = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,	sourceFormat.getSampleRate(),
				16,	channels, channels * 2, sourceFormat.getSampleRate(), false);

			AudioInputStream decoded = source;

			if (!isCompatible(sourceFormat, targetFormat))
			{
				if (!AudioSystem.isConversionSupported(targetFormat, sourceFormat))
				{
					throw new IOException(
						"Unsupported WAV format: " + sourceFormat);
				}

				decoded = AudioSystem.getAudioInputStream(targetFormat, source);
			}

			try (AudioInputStream pcmStream = decoded;
				 ByteArrayOutputStream output = new ByteArrayOutputStream())
			{
				byte[] chunk = new byte[8192];
				int bytesRead;

				while ((bytesRead = pcmStream.read(chunk)) != -1)
				{
					output.write(chunk, 0, bytesRead);
				}

				return new PcmData(
					output.toByteArray(),
					channels,
					(int) targetFormat.getSampleRate()
				);
			}
			finally
			{
				// Close
				decoded.close();
			}
		}
		catch (UnsupportedAudioFileException e)
		{
			throw new IOException("Unsupported WAV audio file.", e);
		}
	}

	private static boolean isCompatible(AudioFormat source, AudioFormat target)
	{
		return source.getEncoding().equals(target.getEncoding())
			&& source.getSampleSizeInBits() == 16
			&& source.getChannels() == target.getChannels()
			&& source.getFrameSize() == target.getFrameSize()
			&& !source.isBigEndian();
	}

}
