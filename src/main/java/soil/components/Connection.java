package soil.components;

import org.jetbrains.annotations.Nullable;

/**
 * An abstract connection that can be open or closed
 */
public interface Connection {

    /**
     * Indicate if the connection is ready to send and receive data.
     * @return
     */
    boolean isOpen();

    /**
     * Set a callback to run when the connection is closed.
     * @param callback
     */
    void onClose(@Nullable Runnable callback);

    /**
     * Close the connection.
     */
    void close();

}
