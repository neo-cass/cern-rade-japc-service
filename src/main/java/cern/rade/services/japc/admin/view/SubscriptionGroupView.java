package cern.rade.services.japc.admin.view;

/**
 * The clients that currently share one subscription: the same parameter (device, property and field) and selector.
 */
public record SubscriptionGroupView(String parameter, String selector, long clients) {
}
