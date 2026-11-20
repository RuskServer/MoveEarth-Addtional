package com.ruskserver.moveearth_addtional.client.gunpack;

import java.net.URI;
import java.util.List;

public record RequiredGunPack(String namespace, String displayName, URI downloadPage) {
    public static final List<RequiredGunPack> ALL = List.of();
}
