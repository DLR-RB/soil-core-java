package de.dlr.soil.connection;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import de.dlr.soil.components.Storage;
import de.dlr.soil.data.Path;
import de.dlr.soil.data.Sample;
import de.dlr.soil.data.SampleTree;
import de.dlr.soil.data.Value;
import de.dlr.soil.encoding.MessageEncoding;
import de.dlr.soil.encoding.binary.BinaryEncoding;
import de.dlr.soil.encoding.json.CompactJsonEncoding;
import de.dlr.soil.encoding.json.JsonEncoding;
import de.dlr.soil.messaging.MessageConnection;
import de.dlr.soil.storage.CurrentStateStorage;
import de.dlr.soil.storage.InMemoryStorage;
import de.dlr.soil.utils.Actor;
import de.dlr.soil.utils.BidirectionalConnection;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Requests and deletions between a remote storage and a hosted storage,
 * with the messages passing through all encodings (Messages.md, "Data request message").
 */
class RequestOverConnectionSpecTests {

    private static final Path PATH = Path.of("a");

    static Stream<Supplier<MessageEncoding>> encodings() {
        return Stream.of(JsonEncoding::new, CompactJsonEncoding::new, BinaryEncoding::new);
    }

    static Stream<org.junit.jupiter.params.provider.Arguments> encodingsAndStorages() {
        return encodings().flatMap(encoding -> Stream.<Supplier<Storage>>of(InMemoryStorage::new, CurrentStateStorage::new)
                .map(storage -> org.junit.jupiter.params.provider.Arguments.of(encoding, storage)));
    }

    private Storage hostedStorage;
    private RemoteStorage remote;
    private MessageConnection hostConnection;
    private MessageConnection remoteConnection;

    private void connect(Supplier<MessageEncoding> encoding, Storage storage) {
        BidirectionalConnection connection = new BidirectionalConnection();
        hostConnection = connection.one.apply(encoding.get());
        hostedStorage = storage;
        new HostedStorage(storage, hostConnection);
        remoteConnection = connection.two.apply(encoding.get());
        remote = new RemoteStorage(remoteConnection, Duration.ofSeconds(5));
    }

    @AfterEach
    void tearDown() {
        if (remote != null) {
            remote.shutdown();
        }
        if (hostedStorage instanceof Actor actor) {
            actor.shutdown();
        }
    }

    private static Instant t(long seconds) {
        return Instant.ofEpochSecond(seconds);
    }

    private void fill(Path path) {
        for (int i = 1; i <= 5; i++) {
            hostedStorage.accept(new Sample(Value.of(i), t(i * 10L)), path).join();
        }
    }

    private SampleTree request(Path path, Instant start, Instant end, Long depth, Long limit) {
        return remote.tree(path, start, end, depth, limit).orTimeout(5, TimeUnit.SECONDS).join();
    }

    @ParameterizedTest
    @MethodSource("encodingsAndStorages")
    void currentValueIsRequestedWithCountOne(Supplier<MessageEncoding> encoding, Supplier<Storage> storage) {
        connect(encoding, storage.get());
        fill(PATH);
        fill(PATH.appending("b"));

        SampleTree tree = request(PATH, null, null, null, 1L);
        assertEquals(List.of(new Sample(Value.of(5), t(50))), tree.samples());
        assertEquals(List.of(new Sample(Value.of(5), t(50))), tree.getChild("b").samples());
    }

    @ParameterizedTest
    @MethodSource("encodingsAndStorages")
    void countZeroReturnsNodesWithoutSamples(Supplier<MessageEncoding> encoding, Supplier<Storage> storage) {
        connect(encoding, storage.get());
        hostedStorage.accept(new Sample(Value.of(1), t(10)), PATH.appending("b", "c")).join();
        hostedStorage.accept(new Sample(Value.of(2), t(10)), PATH.appending("d")).join();

        SampleTree tree = request(PATH, null, null, null, 0L);
        assertEquals(0, tree.numberOfNodesWithSamples());
        assertNotNull(tree.existingTree(Path.of("b", "c")));
        assertNotNull(tree.existingTree(Path.of("d")));
    }

    @ParameterizedTest
    @MethodSource("encodings")
    void missingPathIsAnsweredWithEmptyTree(Supplier<MessageEncoding> encoding) {
        connect(encoding, new InMemoryStorage());
        assertTrue(request(Path.of("missing"), null, null, null, null).isEmpty());
        assertTrue(request(Path.of("missing"), null, null, null, 0L).isEmpty());
        assertTrue(request(Path.of("missing"), null, null, null, 1L).isEmpty());
    }

    @ParameterizedTest
    @MethodSource("encodings")
    void samplesWithoutStartAreNewestFirst(Supplier<MessageEncoding> encoding) {
        connect(encoding, new InMemoryStorage());
        fill(PATH);
        List<Sample> samples = request(PATH, null, null, 0L, null).samples();
        assertEquals(List.of(t(50), t(40), t(30), t(20), t(10)), samples.stream().map(Sample::timestamp).toList());
    }

    @ParameterizedTest
    @MethodSource("encodings")
    void deletionWithCountIsSentToTheHostedStorage(Supplier<MessageEncoding> encoding) throws InterruptedException {
        connect(encoding, new InMemoryStorage());
        fill(PATH);
        fill(PATH.appending("b"));

        remote.delete(PATH, null, null, null, 2L).join();
        long deadline = System.currentTimeMillis() + 5000;
        while (hostedStorage.tree(PATH, null, null, 0L, null).join().samples().size() > 3
                && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }
        assertEquals(3, hostedStorage.tree(PATH, null, null, 0L, null).join().samples().size());
        assertEquals(3, hostedStorage.tree(PATH.appending("b"), null, null, 0L, null).join().samples().size());
        // The oldest samples remain
        assertEquals(t(30), hostedStorage.tree(PATH, null, null, 0L, 1L).join().samples().getFirst().timestamp());
    }
}
