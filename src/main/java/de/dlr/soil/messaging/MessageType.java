package de.dlr.soil.messaging;

/**
 * The type of message used to exchange data between components.
 */
public enum MessageType {

    /** A message containing one or more samples */
    DATA,

    /** A request to receive data */
    REQUEST,

    /** A request to delete data */
    DELETION_REQUEST,

    /** A request to include a path in a subscription */
    SUBSCRIPTION_INCLUSION,

    /** A request to exclude a path in a subscription */
    SUBSCRIPTION_EXCLUSION,

    /** A request to delete a subscription */
    SUBSCRIPTION_DELETION,
}
