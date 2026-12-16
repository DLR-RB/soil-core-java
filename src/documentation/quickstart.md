# SOIL Core in Java - Quick start

[`HelloSoil.java`](examples/HelloSoil.java) is the smallest SOIL program:
it sends a temperature over a network connection, and receives and prints it.
All you need is Java 21 or newer. Run these two commands in the root of this repository:

```bash
curl --create-dirs -o target/soil-core.jar https://repo1.maven.org/maven2/de/dlr/gsoc/mcds/soil/soil-core/1.6.0/soil-core-1.6.0.jar
java -cp target/soil-core.jar src/documentation/examples/HelloSoil.java
```

```
Received at [room, temperature]: 21.5 (double)
```

This is what it does:

```java
// ----- Receiving side -----

// A receiver is anything that takes data. This one prints it.
CompletableFuture<Void> received = new CompletableFuture<>();
Receiver printer = (data, path) -> {
    System.out.println("Received at " + path + ": " + data.newestSample().value());
    received.complete(null);
    return CompletableFuture.completedFuture(null);
};

// Wait for connections, and pass everything that arrives to the printer
TcpSocketServer server = new TcpSocketServer(0); // 0: use any free port
server.onConnection(socket -> {
    // TCP transports bytes. Framing splits them into messages, which are written as JSON.
    MessageConnection connection = socket.apply(new SyncByteLengthFraming()).apply(new JsonEncoding());
    new RemoteTransmitter(printer, connection);
});
server.start();

// ----- Sending side -----

// Connect to the server, using the same framing and encoding
MessageConnection connection = new TcpSocketClient("localhost", server.waitForPort())
    .connect()
    .apply(new SyncByteLengthFraming())
    .apply(new JsonEncoding());

// Send a value. The path says what the value is: the temperature in the room.
connection.acceptCurrent(Value.of(21.5), Path.of("room", "temperature")).join();
```

Both sides run in one program to keep it short. The same code works between two computers:
run each side on its own machine, use a fixed port, and replace `localhost` with the address of the receiver.

## Next steps

The [guide](best_practice.md) explains the concepts step by step, starting with a server which a client writes to,
reads from and subscribes to. More examples are listed in the [Readme](../../Readme.md#examples).
