package com.sevensoupcans.sfsoftware.util.audio.resources;

import static org.lwjgl.system.MemoryUtil.memAlloc;
import static org.lwjgl.system.MemoryUtil.memAllocShort;
import static org.lwjgl.system.MemoryUtil.memFree;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;

import org.lwjgl.openal.AL10;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;
import org.lwjgl.system.MemoryStack;

public final class OggStream implements AutoCloseable
{
	private static final int BUFFER_COUNT = 4;
	private static final int BUFFER_SAMPLES = 8192;

	private ByteBuffer encodedData;
	private ShortBuffer pcm;

	private long decoder;
	private int sourceId;
	private int[] buffers;

	private int channels;
	private int sampleRate;
	private int format;

	private boolean looping;
	private boolean decoderExhausted;
	private boolean finished;
	private boolean disposed;

	public OggStream(InputStream input, boolean looping, float volume, float pitch) throws IOException
	{
		this.looping = looping;

		byte[] compressedData = readAllBytes(input);

		encodedData = memAlloc(compressedData.length);
		encodedData.put(compressedData);
		encodedData.flip();

		try
		{
			initializeDecoder();
			initializeOpenAL(volume, pitch);
		}
		catch (RuntimeException e)
		{
			close();
			throw e;
		}
	}

	private byte[] readAllBytes(InputStream input) throws IOException
	{
		try (ByteArrayOutputStream output = new ByteArrayOutputStream())
		{
			byte[] chunk = new byte[8192];
			int bytesRead;

			while ((bytesRead = input.read(chunk)) != -1)
				output.write(chunk, 0, bytesRead);

			return output.toByteArray();
		}
	}

	private void initializeDecoder()
	{
		try (MemoryStack stack = MemoryStack.stackPush())
		{
			IntBuffer error = stack.mallocInt(1);

			decoder = STBVorbis.stb_vorbis_open_memory(encodedData,	error, null);
			if (decoder == 0L)
				throw new IllegalStateException("Unable to open OGG Vorbis stream. Error: " + error.get(0));

			STBVorbisInfo info = STBVorbisInfo.malloc(stack);

			STBVorbis.stb_vorbis_get_info(decoder, info);

			channels = info.channels();
			sampleRate = info.sample_rate();

			if (channels != 1 && channels != 2)
			{
				throw new IllegalStateException("Unsupported OGG channel count: " + channels);
			}

			format = channels == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16;
		}

		pcm = memAllocShort(BUFFER_SAMPLES * channels);
	}

	private void initializeOpenAL(float volume, float pitch)
	{
		sourceId = AL10.alGenSources();
		if (sourceId == 0)
			throw new IllegalStateException("Unable to generate OpenAL music source.");

		buffers = new int[BUFFER_COUNT];

		for (int i = 0; i < BUFFER_COUNT; i++)
			buffers[i] = AL10.alGenBuffers();

		AL10.alSourcef(sourceId, AL10.AL_GAIN, clamp(volume));
		AL10.alSourcef(sourceId, AL10.AL_PITCH, pitch);
	}

	private static float clamp(float value)
	{
		return Math.max(0.0f, Math.min(1.0f, value));
	}

	public boolean start()
	{
		if (disposed)
			throw new IllegalStateException("OGG stream has been disposed.");

		int queued = 0;
		for (int buffer : buffers)
		{
			if (fillBuffer(buffer))
			{
				AL10.alSourceQueueBuffers(sourceId, buffer);
				queued++;
			}
		}

		if (queued == 0)
		{
			finished = true;
			return false;
		}

		AL10.alSourcePlay(sourceId);

		return true;
	}

	private boolean fillBuffer(int bufferId)
	{
		pcm.clear();

		int samples = STBVorbis.stb_vorbis_get_samples_short_interleaved(decoder, channels, pcm);
		if (samples == 0 && looping)
		{
			STBVorbis.stb_vorbis_seek_start(decoder);
			pcm.clear();
			samples = STBVorbis.stb_vorbis_get_samples_short_interleaved(decoder, channels, pcm);
		}

		if (samples == 0)
		{
			decoderExhausted = true;
			return false;
		}

		pcm.position(0);
		pcm.limit(samples * channels);

		AL10.alBufferData(bufferId,	format,	pcm, sampleRate);

		return true;
	}

	public void update()
	{
		if (disposed || finished)
			return;

		int processed = AL10.alGetSourcei(sourceId, AL10.AL_BUFFERS_PROCESSED);
		for (int i = 0; i < processed; i++)
		{
			int buffer = AL10.alSourceUnqueueBuffers(sourceId);
			if (fillBuffer(buffer))
				AL10.alSourceQueueBuffers(sourceId, buffer);
		}

		int queued = AL10.alGetSourcei(sourceId, AL10.AL_BUFFERS_QUEUED);
		if (queued == 0 && decoderExhausted)
		{
			finished = true;
			return;
		}

		// Recover if OpenAL stopped after a temporary queue underrun.
		if (queued > 0 && AL10.alGetSourcei(sourceId, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING)
			AL10.alSourcePlay(sourceId);
	}

	public boolean isPlaying()
	{
		return !finished && !disposed && AL10.alGetSourcei(sourceId, AL10.AL_SOURCE_STATE) == AL10.AL_PLAYING;
	}

	public boolean isFinished()
	{
		return finished || disposed;
	}

	public void setVolume(float volume)
	{
		if (!disposed)
			AL10.alSourcef(sourceId, AL10.AL_GAIN, clamp(volume));
	}

	public void setPitch(float pitch)
	{
		if (!disposed)
			AL10.alSourcef(sourceId, AL10.AL_PITCH, pitch);
	}

	public void setLooping(boolean looping)
	{
		this.looping = looping;
	}

	@Override
	public void close()
	{
		if (disposed)
			return;

		disposed = true;

		if (sourceId != 0)
		{
			AL10.alSourceStop(sourceId);
			AL10.alDeleteSources(sourceId);
			sourceId = 0;
		}

		if (buffers != null)
		{
			for (int buffer : buffers)
			{
				if (buffer != 0)
				{
					AL10.alDeleteBuffers(buffer);
				}
			}

			buffers = null;
		}

		if (decoder != 0L)
		{
			STBVorbis.stb_vorbis_close(decoder);
			decoder = 0L;
		}

		if (pcm != null)
		{
			memFree(pcm);
			pcm = null;
		}

		if (encodedData != null)
		{
			memFree(encodedData);
			encodedData = null;
		}
	}
}
