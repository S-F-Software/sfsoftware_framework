package com.sevensoupcans.sfsoftware.util.audio;

import java.nio.ByteBuffer;

import org.lwjgl.openal.AL10;
import org.lwjgl.system.MemoryUtil;

import com.sevensoupcans.sfsoftware.util.audio.resources.PcmData;

public final class SoundBuffer
{
	private final int bufferId;
	private boolean disposed;

	public SoundBuffer(PcmData pcm)
	{
		bufferId = AL10.alGenBuffers();

		if (bufferId == 0)
			throw new IllegalStateException("OpenAL failed to generate an audio buffer.");

		ByteBuffer data = MemoryUtil.memAlloc(pcm.getData().length);
		try
		{
			data.put(pcm.getData());
			data.flip();

			AL10.alBufferData(bufferId, pcm.getOpenAlFormat(), data, pcm.getSampleRate());

			int error = AL10.alGetError();
			if (error != AL10.AL_NO_ERROR)
				throw new IllegalStateException("OpenAL failed to upload audio buffer. Error: " + error);
		}
		catch (RuntimeException e)
		{
			AL10.alDeleteBuffers(bufferId);
			throw e;
		}
		finally
		{
			MemoryUtil.memFree(data);
		}
	}

	int getId()
	{
		return bufferId;
	}

	void dispose()
	{
		if (!disposed)
		{
			AL10.alDeleteBuffers(bufferId);
			disposed = true;
		}
	}
}