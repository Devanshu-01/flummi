package de.otto.flummi.util;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import de.otto.flummi.response.HttpServerErrorException;  // UPDATED IMPORT
import org.asynchttpclient.Response;

import static de.otto.flummi.util.HttpConstants.HTTP_OK;

/**
 * Validates and parses HTTP responses from Elasticsearch
 */
public class HttpResponseValidator {
    private final Gson gson;

    public HttpResponseValidator(Gson gson) {
        this.gson = gson;
    }

    /**
     * Validates response status and parses JSON body
     * @param response HTTP response to validate
     * @return Parsed JSON object
     * @throws HttpServerErrorException if status code is not 200
     */
    public JsonObject validateAndParseResponse(Response response) {
        if (response.getStatusCode() != HTTP_OK) {
            throw HttpServerErrorException.fromResponse(response);
        }
        String responseBody = new String(response.getResponseBodyAsBytes());
        return gson.fromJson(responseBody, JsonObject.class);
    }
}