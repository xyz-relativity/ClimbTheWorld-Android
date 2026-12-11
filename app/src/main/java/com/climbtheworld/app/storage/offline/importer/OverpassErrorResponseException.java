package com.climbtheworld.app.storage.offline.importer;

import java.io.IOException;

/**
 * Overpass answered successfully, but with an error or without the list of elements, so the
 * response holds no country to import.
 */
public class OverpassErrorResponseException extends IOException {
	public OverpassErrorResponseException(String message) {
		super(message);
	}
}
