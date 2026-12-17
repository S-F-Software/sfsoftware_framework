
package com.sevensoupcans.sfsoftware.util.audio;

import org.lwjgl.openal.AL10;

public class SoundEffect
{
	/*
	 * Consider moving this.
	 */
	private static float clamp(float value)
	{
		return Math.max(0.0f, Math.min(1.0f, value));
	}
	
	private final SoundBuffer associatedBuffer;
	private final String name;
	private float instanceVolume = 1.0f;
	private int sourceId;

	public SoundEffect(final SoundBuffer associatedBuffer, final String soundName)
	{
		this.associatedBuffer = associatedBuffer;
		this.name = soundName;
	}
	
	public SoundEffect(final String soundName)
	{
		this(Sound.getSoundEffect(soundName), soundName);
	}

	public void disposeSource()
	{
		if (sourceId != 0)
		{
			AL10.alSourceStop(sourceId);
			AL10.alDeleteSources(sourceId);

			sourceId = 0;
		}

		Sound.getActiveSounds().remove(this);
	}

	public String getName()
	{
		return name;
	}

	public boolean isPlaying()
	{
		return sourceId != 0 && AL10.alGetSourcei(sourceId,	AL10.AL_SOURCE_STATE) == AL10.AL_PLAYING;
	}

	public void loop(float pitch)
	{
		play(pitch, true);
	}

	public void play()
	{
		play(1.0f, false);
	}
	
	public void play(float pitch)
	{
		play(pitch, false);
	}

	public void play(float pitch, boolean loop)
	{
		playInternal(pitch, 1.0f, loop);
	}

	/*
	 * Consider moving into Sound and keeping all OpenAL code in that manager class.
	 */
	public void playInternal(float pitch, float volume, boolean loop)
	{
		if (!Sound.isInitialized())
			throw new IllegalStateException("OpenAL has not been initialized.");

		stop();

		sourceId = AL10.alGenSources();

		if (sourceId == 0)
			throw new IllegalStateException("OpenAL failed to generate an audio source.");

		instanceVolume = clamp(volume);
		
		AL10.alSourcei(sourceId, AL10.AL_BUFFER, associatedBuffer.getId());
		AL10.alSourcef(sourceId, AL10.AL_PITCH, pitch);
		AL10.alSourcef(sourceId, AL10.AL_GAIN, clamp(instanceVolume * Sound.getSoundEffectVolume()));
		AL10.alSourcei(sourceId, AL10.AL_LOOPING, loop ? AL10.AL_TRUE : AL10.AL_FALSE);
		AL10.alSourcePlay(sourceId);

		Sound.getActiveSounds().add(this);
	}

	public void setVolume(float volume)
	{
	    instanceVolume = clamp(volume);
	    updateVolume();
	}
	
	public void stop()
	{
		disposeSource();
	}

	public void updateVolume()
	{
		if (sourceId != 0)
		{
			// Individual Sound instances store their own requested gain. The global multiplier is applied here.
			AL10.alSourcef(sourceId, AL10.AL_GAIN, clamp(instanceVolume * Sound.getSoundEffectVolume()));
		}
	}
}
