package com.beckytidus.girlfriendmod.phone;

import com.beckytidus.girlfriendmod.GirlfriendMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Phone messages: you -> her (Text) and her -> you (Message, optionally a selfie). */
public final class PhonePayloads {
    private PhonePayloads() {
    }

    public record Text(String text) implements CustomPacketPayload {
        public static final Type<Text> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "phone_text"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Text> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(200), Text::text, Text::new);

        @Override
        public Type<Text> type() {
            return TYPE;
        }
    }

    /** skin empty = plain text; otherwise a selfie of her in that skin + clothes. */
    public record Message(String from, String text, String skin, String clothes) implements CustomPacketPayload {
        public static final Type<Message> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "phone_message"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Message> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), Message::from,
            ByteBufCodecs.stringUtf8(300), Message::text,
            ByteBufCodecs.stringUtf8(128), Message::skin,
            ByteBufCodecs.stringUtf8(32000), Message::clothes, // (big enough for a shop's whole list, or the travel menu with every place)
            Message::new);

        @Override
        public Type<Message> type() {
            return TYPE;
        }
    }

    /** A book to show (her diary): pages separated by \u0001. */
    public record Book(String title, String pages) implements CustomPacketPayload {
        public static final Type<Book> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "book"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Book> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64), Book::title,
            ByteBufCodecs.stringUtf8(30000), Book::pages,
            Book::new);

        @Override
        public Type<Book> type() {
            return TYPE;
        }
    }

    /**
     * She's taking a selfie: the client snaps a real in-game photo from her phone's spot.
     * look: outfit to show instead of what she's wearing ("" = as she is, may end in #blush).
     * skin/clothes: a posed photo to use instead if she's too far away to be seen.
     */
    public record Selfie(int entity, String from, String caption, String look, String skin, String clothes) implements CustomPacketPayload {
        public static final Type<Selfie> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "selfie"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Selfie> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Selfie::entity,
            ByteBufCodecs.stringUtf8(64), Selfie::from,
            ByteBufCodecs.stringUtf8(300), Selfie::caption,
            ByteBufCodecs.stringUtf8(2000), Selfie::look,
            ByteBufCodecs.stringUtf8(128), Selfie::skin,
            ByteBufCodecs.stringUtf8(2000), Selfie::clothes,
            Selfie::new);

        @Override
        public Type<Selfie> type() {
            return TYPE;
        }
    }

    /** Print one of her selfies from the phone's Pics as a photo (map) for the wall: 128x128 map colour ids. */
    public record Print(byte[] pixels, String caption) implements CustomPacketPayload {
        public static final Type<Print> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "print_photo"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Print> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE_ARRAY, Print::pixels,
            ByteBufCodecs.stringUtf8(64), Print::caption,
            Print::new);

        @Override
        public Type<Print> type() {
            return TYPE;
        }
    }

    /** A photo from the camera: 128x128 map colour ids. */
    public record Photo(byte[] pixels, String caption) implements CustomPacketPayload {
        public static final Type<Photo> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "photo"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Photo> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE_ARRAY, Photo::pixels,
            ByteBufCodecs.stringUtf8(64), Photo::caption,
            Photo::new);

        @Override
        public Type<Photo> type() {
            return TYPE;
        }
    }

    /** She asks you something: show the Yes/No overlay (question "__close__" closes it). */
    public record Ask(int entity, int seq, String question) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "ask"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ask> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Ask::entity,
            ByteBufCodecs.VAR_INT, Ask::seq,
            ByteBufCodecs.stringUtf8(400), Ask::question,
            Ask::new);

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    /** Your answer to her question. */
    public record Answer(int entity, int seq, boolean yes) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = new Type<>(Identifier.fromNamespaceAndPath(GirlfriendMod.MOD_ID, "answer"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Answer> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Answer::entity,
            ByteBufCodecs.VAR_INT, Answer::seq,
            ByteBufCodecs.BOOL, Answer::yes,
            Answer::new);

        @Override
        public Type<Answer> type() {
            return TYPE;
        }
    }
}
