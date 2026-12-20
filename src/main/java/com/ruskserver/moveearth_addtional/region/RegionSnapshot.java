package com.ruskserver.moveearth_addtional.region;

import java.util.List;

/**
 * Regional resource information for the player's position.
 *
 * <p>The sky atlas also lists planned mining plant counts across all provinces.
 *
 * @param id         the region, 0 when the player is outside any
 * @param exclusives the strategic resources or plant materials found here
 * @param elsewhere  the strategic resources that belong to other regions
 * @param specialty  the common material it has more of than its neighbours
 * @param shortage   the one it has less of
 * @param traceShare the share of an absent resource that still turns up here
 * @param plants     the materials are from the sky island mining plant atlas
 * @param provinces  scheduled plant counts for each sky province
 */
public record RegionSnapshot(int id, List<String> exclusives, List<String> elsewhere,
                             String specialty, String shortage, double traceShare, boolean plants,
                             List<PlantProvince> provinces) {

    public RegionSnapshot(int id, List<String> exclusives, List<String> elsewhere,
                          String specialty, String shortage, double traceShare) {
        this(id, exclusives, elsewhere, specialty, shortage, traceShare, false);
    }

    public RegionSnapshot(int id, List<String> exclusives, List<String> elsewhere,
                          String specialty, String shortage, double traceShare, boolean plants) {
        this(id, exclusives, elsewhere, specialty, shortage, traceShare, plants, List.of());
    }

    public RegionSnapshot {
        exclusives = exclusives == null ? List.of() : List.copyOf(exclusives);
        elsewhere = elsewhere == null ? List.of() : List.copyOf(elsewhere);
        specialty = specialty == null ? "" : specialty;
        shortage = shortage == null ? "" : shortage;
        provinces = List.copyOf(provinces);
    }

    public static RegionSnapshot skyAtlas(int current, List<PlantProvince> provinces) {
        List<String> local = provinces.stream().filter(province -> province.id() == current)
                .findFirst().stream().flatMap(province -> province.supplies().stream())
                .map(PlantSupply::material).sorted().toList();
        List<String> elsewhere = provinces.stream().flatMap(province -> province.supplies().stream())
                .map(PlantSupply::material).distinct().filter(material -> !local.contains(material)).sorted().toList();
        return new RegionSnapshot(current, local, elsewhere, "", "", 0.0, true, provinces);
    }

    public record PlantProvince(int id, List<PlantSupply> supplies) {
        public PlantProvince { supplies = List.copyOf(supplies); }
    }

    public record PlantSupply(String material, int sites, boolean common) {}

    /** Nowhere: outside any region, or before an answer has arrived. */
    public static RegionSnapshot none() {
        return new RegionSnapshot(0, List.of(), List.of(), "", "", 0.0);
    }

    public boolean known() {
        return id > 0;
    }
}
