package br.com.jaiminho.model;

import java.util.List;

public record WorkspaceCatalog(List<Collection> collections, List<Folder> folders, List<RequestSummary> requests,
                               List<ResponseSummary> responses) {
    public record Location(long collectionId, Long folderId) {}
    public record Collection(long id, String name) {}
    public record Folder(long id, Location parent, String name) {}
    public record RequestSummary(long id, Location location, String name, String method) {}
    public record ResponseSummary(long id, long requestId, String name) {}
}
