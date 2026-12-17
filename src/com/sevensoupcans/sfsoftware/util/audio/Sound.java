package com.sevensoupcans.sfsoftware.util.audio;

import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCCapabilities;

import com.sevensoupcans.sfsoftware.util.audio.resources.AudioDecoder;
import com.sevensoupcans.sfsoftware.util.audio.resources.OggStream;
import com.sevensoupcans.sfsoftware.util.audio.resources.PcmData;
import com.sevensoupcans.sfsoftware.util.resources.ClasspathHelper;
import com.sevensoupcans.sfsoftware.util.resources.FileUtils;
import com.sevensoupcans.sfsoftware.util.resources.ResourceUtils;

public final class Sound
{
	private static final class OggResource
	{
		final String resourcePath;
		final Class<?> invokingClass;

		OggResource(String resourcePath, Class<?> invokingClass)
		{
			this.resourcePath = resourcePath;
			this.invokingClass = invokingClass;
		}
	}

	public static final String AUDIO_PATH = "res/audio";
	private static boolean initialized = false;

	private static boolean verbose = false;
	private static long device;

	private static long context;
	private static float musicVolume = 1.0f;
	private static float soundEffectVolume = 1.0f;

	
	private static OggStream musicStream;
	private static float musicPitch = 1.0f;
	
	private static final Map<String, SoundBuffer> soundLib = new HashMap<String, SoundBuffer>();
	private static final Map<String, OggResource> musicLib = new HashMap<String, OggResource>();

	private static final Set<SoundEffect> activeSounds = new HashSet<SoundEffect>();

	private static float clamp(float value)
	{
		return Math.max(0.0f, Math.min(1.0f, value));
	}

	public static void destroy()
	{
		if (!initialized && device == 0L)
			return;

		// All OpenAL resource operations must happen while the context is current.
		if (context != 0L)
			ALC10.alcMakeContextCurrent(context);

		for (SoundEffect sound : new ArrayList<SoundEffect>(activeSounds))
			sound.stop();

		activeSounds.clear();

		for (SoundBuffer buffer : soundLib.values())
			buffer.dispose();

		soundLib.clear();
		musicLib.clear();

		if (context != 0L)
		{
			ALC10.alcMakeContextCurrent(0L);

			ALC.destroy();

			ALC10.alcDestroyContext(context);
			context = 0L;
		}

		if (device != 0L)
		{
			ALC10.alcCloseDevice(device);
			device = 0L;
		}

		initialized = false;

		if (verbose)
			System.out.println("OpenAL destroyed.");
	}

	public static Set<SoundEffect> getActiveSounds()
	{
		return activeSounds;
	}
	
	public static float getMusicVolume()
	{
		return musicVolume;
	}

	private static String getResourceName(String file)
	{
		int extensionIndex = file.lastIndexOf('.');
		return extensionIndex >= 0 ? file.substring(0, extensionIndex) : file;
	}

	public static SoundBuffer getSoundEffect(String soundName)
	{
		return soundLib.get(soundName);
	}

	public static float getSoundEffectVolume()
	{
		return soundEffectVolume;
	}

	public static void initialize()
	{
		if (initialized)
			return;

		device = ALC10.alcOpenDevice((java.nio.ByteBuffer) null);
		if (device == 0L)
			throw new IllegalStateException("Unable to open the default OpenAL audio device.");

		try
		{
			context = ALC10.alcCreateContext(device, (java.nio.IntBuffer) null);
			
			if (context == 0L)
				throw new IllegalStateException("Unable to create an OpenAL context.");

			if (!ALC10.alcMakeContextCurrent(context))
				throw new IllegalStateException("Unable to make the OpenAL context current.");

			ALCCapabilities alcCapabilities = ALC.createCapabilities(device);
			AL.createCapabilities(alcCapabilities);

			initialized = true;

			if (verbose)
				System.out.println("OpenAL initialized.");
		}
		catch (RuntimeException e)
		{
			destroy();
			throw e;
		}
	}

	public static boolean isInitialized()
	{
		return initialized;
	}

	public static boolean isMusicPlaying()
	{
		return musicStream != null && musicStream.isPlaying();
	}

	public static void loadAudio(Class<?> invokingClass)
	{
		loadAudio(AUDIO_PATH, invokingClass);
	}

	public static void loadAudio(String audioResourcePath, Class<?> invokingClass)
	{
		initialize();

		loadOggs(audioResourcePath, invokingClass);
		loadWaves(audioResourcePath, invokingClass);
	}

	public static void loadOggs(String audioResourcePath, Class<?> invokingClass)
	{
		try
		{
			Arrays.stream(FileUtils.getResourceListing(audioResourcePath, "ogg", ClasspathHelper.getClasspath(invokingClass)))
				.filter(file -> file.toLowerCase().endsWith(".ogg"))
				.forEach(file ->
				{
					String name = getResourceName(file);
					String resourcePath = audioResourcePath + "/" + file;
	
					musicLib.put(name, new OggResource(resourcePath, invokingClass));
	
					if (verbose)
						System.out.println("Registered music file '" + name + "'");
				});
		}
		catch (IOException | URISyntaxException e)
		{
			e.printStackTrace();
		}
	}

	public static void loadWaves(String audioResourcePath, Class<?> invokingClass)
	{
		try
		{
			Arrays.stream(FileUtils.getResourceListing(audioResourcePath, "wav", ClasspathHelper.getClasspath(invokingClass)))
				.filter(file -> file.toLowerCase().endsWith(".wav"))
				.forEach(file ->
				{
					String name = getResourceName(file);
					String resourcePath = audioResourcePath + "/" + file;
	
					try (InputStream stream = ResourceUtils.getResourceAsStream(resourcePath, invokingClass))
					{
						PcmData pcm = AudioDecoder.decodeWav(stream);
						SoundBuffer buffer = new SoundBuffer(pcm);
						SoundBuffer previous = soundLib.put(name, buffer);
	
						if (previous != null)
							previous.dispose();
	
						if (verbose)
							System.out.println("Loaded sound '" + name + "'");
					}
					catch (IOException | RuntimeException e)
					{
						System.err.println("Failed to load sound file '" + name + "': " + e.getMessage());
					}
				});
		}
		catch (IOException | URISyntaxException e)
		{
			e.printStackTrace();
		}
	}

	public static String playMusic()
	{
		return playMusic(new String[0]);
	}

	public static void playMusic(String songName)
	{
		playMusic(songName, false);
	}

	public static void playMusic(String songName, boolean loopSong)
	{
		OggResource resource = musicLib.get(songName);
		
		if (resource == null)
			return;

		stopMusic();

		try (InputStream stream = ResourceUtils.getResourceAsStream(resource.resourcePath, resource.invokingClass))
		{
			musicStream = new OggStream(stream, loopSong, musicVolume, musicPitch);

			if (!musicStream.start())
				stopMusic();
		}
		catch (IOException | RuntimeException e)
		{
			stopMusic();
			System.err.println("Unable to play music '" + songName + "': " + e.getMessage());
		}
	}

	public static String playMusic(String[] doNotPlayList)
	{
		List<String> keys =	new ArrayList<String>(musicLib.keySet());

		if (doNotPlayList != null)
			keys.removeAll(Arrays.asList(doNotPlayList));

		if (keys.isEmpty())
			return null;

		String songName =keys.get(new Random().nextInt(keys.size()));

		playMusic(songName, true);

		return songName;
	}

	public static SoundEffect playSound(String soundName)
	{
		return playSound(soundName, 1.0f);
	}

	public static SoundEffect playSound(String soundName, float pitch)
	{
		return playSound(soundName,	pitch, 1.0f, false);
	}

	public static SoundEffect playSound(String soundName, float pitch, float volume, boolean loop)
	{
		SoundBuffer buffer = soundLib.get(soundName);

		if (buffer == null)
			return null;

		SoundEffect sound = new SoundEffect(buffer, soundName);
		sound.playInternal(pitch, volume, loop);

		return sound;
	}

	public static void setMusicPitch(float pitch)
	{
		musicPitch = pitch;

		if (musicStream != null)
		{
			musicStream.setPitch(pitch);
		}
	}

	public static void setMusicVolume(float volume)
	{
		musicVolume = clamp(volume);

		if (musicStream != null)
			musicStream.setVolume(musicVolume);
	}

	public static void setSoundEffectVolume(float volume)
	{
		soundEffectVolume = clamp(volume);
		for (SoundEffect sound : activeSounds)
			sound.updateVolume();
	}
	
	public static void stopMusic()
	{
		if (musicStream != null)
		{
			musicStream.close();
			musicStream = null;
		}
	}

	public static void stopSoundEffects(String soundName)
	{
	    for (SoundEffect sound : new ArrayList<SoundEffect>(activeSounds))
	    {
	        if (sound.getName().equals(soundName))
	            sound.stop();
	    }
	}

	public static void update()
	{
		if (!initialized)
			return;

		for (SoundEffect sound : new ArrayList<SoundEffect>(activeSounds))
		{
			if (!sound.isPlaying())
				sound.disposeSource();
		}

		if (musicStream != null)
		{
			musicStream.update();
			if (musicStream.isFinished())
				stopMusic();
		}
	}
}
