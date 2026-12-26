package dev.anarchia;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.openal.AL10;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libc.LibCStdlib;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Toca um som do usuario quando o dano em alguem foi causado por voce. */
public class HitSound extends Module {
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("anarchia-sons");
    private static final String[] FILES = {"yahulhul", "som2", "som3"};
    private static final int MAX_BYTES = 3 * 1024 * 1024, MAX_SECONDS = 10;
    private final int[] buffers = new int[3]; // 0 = nao carregado, -1 = falhou
    private final int[] sources = new int[4];
    private int next;

    private record Pcm(short[] data, int channels, int rate) {}

    HitSound() {
        super("HitSound", Category.COMBAT);
        choice("Som", 0, "YAHULHUL", "Som2", "Som3");
        option("VolYahul", 100, 0, 100, 10);
        option("TomYahul", 100, 50, 200, 10);
        option("VolSom2", 100, 0, 100, 10);
        option("TomSom2", 100, 50, 200, 10);
        option("VolSom3", 100, 0, 100, 10);
        option("TomSom3", 100, 50, 200, 10);
        try {
            Files.createDirectories(DIR);
        } catch (IOException e) {
            Anarchia.LOG.warn("Nao foi possivel criar a pasta de sons", e);
        }
    }

    public void onDamage(int victim, int cause) {
        var player = MinecraftClient.getInstance().player;
        if (enabled && player != null && cause == player.getId() && victim != cause) play();
    }

    // mudar uma opcao no menu toca o som para testar
    @Override void onSettingChanged() {
        for (int i = 0; i < buffers.length; i++) {
            if (buffers[i] < 0) buffers[i] = 0;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.world != null && mc.currentScreen != null) play();
    }

    private void play() {
        int slot = val(0);
        if (buffers[slot] == 0) buffers[slot] = load(FILES[slot]);
        if (buffers[slot] < 0) return;
        if (sources[next] == 0) sources[next] = AL10.alGenSources();
        int source = sources[next];
        next = (next + 1) % sources.length;
        AL10.alSourceStop(source);
        AL10.alSourcei(source, AL10.AL_BUFFER, buffers[slot]);
        AL10.alSourcei(source, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
        AL10.alSource3f(source, AL10.AL_POSITION, 0, 0, 0);
        AL10.alSourcef(source, AL10.AL_GAIN, val(1 + slot * 2) / 100f);
        AL10.alSourcef(source, AL10.AL_PITCH, val(2 + slot * 2) / 100f);
        AL10.alSourcePlay(source);
    }

    // chamado antes de o Minecraft fechar o audio e ao desligar o modulo
    public void release() {
        for (int i = 0; i < sources.length; i++) {
            if (sources[i] == 0) continue;
            AL10.alSourceStop(sources[i]);
            AL10.alDeleteSources(sources[i]);
            sources[i] = 0;
        }
        for (int i = 0; i < buffers.length; i++) {
            if (buffers[i] > 0) AL10.alDeleteBuffers(buffers[i]);
            buffers[i] = 0;
        }
    }

    @Override public void onDisable(MinecraftClient mc) {
        release();
    }

    private int load(String name) {
        try {
            for (String type : new String[]{"ogg", "wav", "mp3"}) {
                Path file = DIR.resolve(name + "." + type);
                if (!Files.exists(file)) continue;
                if (Files.size(file) > MAX_BYTES) {
                    Theme.notify("Som maior que 3 MB: " + name + "." + type);
                    return -1;
                }
                byte[] bytes = Files.readAllBytes(file);
                Pcm pcm = type.equals("ogg") ? ogg(bytes) : type.equals("wav") ? wav(bytes) : mp3(bytes);
                if (pcm.channels() < 1 || pcm.channels() > 2 || pcm.data().length == 0) throw new IOException("audio vazio ou com mais de 2 canais");
                int length = Math.min(pcm.data().length, pcm.rate() * pcm.channels() * MAX_SECONDS);
                int buffer = AL10.alGenBuffers();
                AL10.alBufferData(buffer, pcm.channels() == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16,
                    Arrays.copyOf(pcm.data(), length), pcm.rate());
                return buffer;
            }
            Theme.notify("Falta config/anarchia-sons/" + name + " (ogg, wav ou mp3)");
        } catch (Exception e) {
            Anarchia.LOG.warn("Som invalido: {}", name, e);
            Theme.notify("Som invalido: " + name);
        }
        return -1;
    }

    private static Pcm ogg(byte[] bytes) throws IOException {
        ByteBuffer memory = MemoryUtil.memAlloc(bytes.length);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            memory.put(bytes).flip();
            IntBuffer channels = stack.mallocInt(1), rate = stack.mallocInt(1);
            ShortBuffer out = STBVorbis.stb_vorbis_decode_memory(memory, channels, rate);
            if (out == null) throw new IOException("OGG invalido (precisa ser Vorbis)");
            short[] data = new short[out.remaining()];
            out.get(0, data);
            LibCStdlib.free(out);
            return new Pcm(data, channels.get(0), rate.get(0));
        } finally {
            MemoryUtil.memFree(memory);
        }
    }

    // WAV PCM de 8 ou 16 bits
    private static Pcm wav(byte[] bytes) throws IOException {
        ByteBuffer in = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        if (bytes.length < 12 || in.getInt(0) != 0x46464952 || in.getInt(8) != 0x45564157) throw new IOException("nao e WAV");
        int position = 12, format = 0, channels = 0, rate = 0, bits = 0;
        while (position + 8 <= bytes.length) {
            int id = in.getInt(position), size = in.getInt(position + 4), start = position + 8;
            if (size < 0) break;
            if (id == 0x20746D66 && start + 16 <= bytes.length) {
                format = in.getShort(start) & 0xFFFF;
                channels = in.getShort(start + 2);
                rate = in.getInt(start + 4);
                bits = in.getShort(start + 14);
            } else if (id == 0x61746164) {
                if (format != 1 && format != 0xFFFE || bits != 8 && bits != 16) throw new IOException("WAV precisa ser PCM 8 ou 16 bits");
                short[] data = new short[Math.min(size, bytes.length - start) / (bits / 8)];
                for (int i = 0; i < data.length; i++) {
                    data[i] = bits == 16 ? in.getShort(start + i * 2) : (short) (((bytes[start + i] & 0xFF) - 128) << 8);
                }
                return new Pcm(data, channels, rate);
            }
            position = start + size + (size & 1);
        }
        throw new IOException("WAV sem dados");
    }

    private static Pcm mp3(byte[] bytes) throws Exception {
        Bitstream stream = new Bitstream(new ByteArrayInputStream(bytes));
        Decoder decoder = new Decoder();
        short[] data = new short[1 << 16];
        int length = 0, channels = 0, rate = 0;
        try {
            Header header;
            while ((header = stream.readFrame()) != null) {
                SampleBuffer frame = (SampleBuffer) decoder.decodeFrame(header, stream);
                channels = frame.getChannelCount();
                rate = frame.getSampleFrequency();
                int count = frame.getBufferLength();
                if (length + count > data.length) data = Arrays.copyOf(data, Math.max(data.length * 2, length + count));
                System.arraycopy(frame.getBuffer(), 0, data, length, count);
                length += count;
                stream.closeFrame();
                if (length >= rate * channels * MAX_SECONDS) break;
            }
        } finally {
            stream.close();
        }
        return new Pcm(Arrays.copyOf(data, length), channels, rate);
    }
}
