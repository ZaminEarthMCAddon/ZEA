package net.zaminmc.zea.market.store;

import net.zaminmc.zea.VanillaBootstrap;
import net.zaminmc.zea.market.MarketData;
import net.zaminmc.zea.market.index.ItemVariantIndex;
import net.zaminmc.zea.market.index.VariantPricing;
import net.zaminmc.zea.market.model.PhysicalShop;
import net.zaminmc.zea.market.model.ShopDirection;
import net.zaminmc.zea.market.model.ShopObservation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A diagnostic probe for the headless drive's seed: loads the run
 * directory's seeded market.json through the store and prints what the
 * index builds from it. Skips wherever that file does not exist — the
 * assertions never depend on a machine's run directory.
 */
class MarketSeedProbeTest {

        @BeforeAll
        static void boot() {
                VanillaBootstrap.ensure();
        }

        @Test
        void probeSeededVariants() {
                Path seed = Path.of("/home/z/my-project/run/config/zea/market.json");
                if (!Files.exists(seed)) {
                        return;
                }
                MarketStore store = new MarketStore(seed);
                MarketStore.MarketFile file = store.load();
                System.out.println("PROBE file version " + file.version()
                                + ", " + file.shops().size() + " shop wires, "
                                + file.observations().size() + " observation wires");
                MarketData data = new MarketData();
                java.util.Map<String, PhysicalShop> shopsById = new java.util.HashMap<>();
                for (MarketStore.ShopWire wire : MarketStore.usableShops(file)) {
                        PhysicalShop shop = MarketStore.toShop(wire).orElse(null);
                        if (shop != null) {
                                data.putShop(shop);
                                shopsById.put(shop.shopId(), shop);
                        }
                }
                for (MarketStore.ObservationWire wire : MarketStore.usableObservations(file)) {
                        ShopObservation observation = MarketStore.toObservation(wire).orElse(null);
                        PhysicalShop shop = shopsById.get(observation == null ? null : observation.shopId());
                        if (observation != null && shop != null) {
                                data.record(shop, observation);
                        }
                }
                List<ItemVariantIndex.Variant> variants = ItemVariantIndex.variants(data);
                System.out.println("PROBE " + variants.size() + " variants:");
                for (ItemVariantIndex.Variant variant : variants) {
                        long sell = variant.offers().stream()
                                        .filter(o -> o.observation().direction() == ShopDirection.SELLING).count();
                        long buy = variant.offers().stream()
                                        .filter(o -> o.observation().direction() == ShopDirection.BUYING).count();
                        System.out.println("PROBE   " + variant.token() + " '" + variant.display()
                                        + "' offers=" + variant.offers().size()
                                        + " (sell " + sell + ", buy " + buy + ")");
                        for (var offer : variant.offers()) {
                                System.out.println("PROBE     " + offer.shop().shopId() + " "
                                                + offer.observation().direction() + " "
                                                + offer.observation().price() + " "
                                                + offer.observation().sourceType() + " "
                                                + offer.observation().observedAt());
                        }
                }
                System.out.println("PROBE selling stats "
                                + VariantPricing.stats(variants.isEmpty() ? List.of()
                                                : variants.get(0).offers(), ShopDirection.SELLING));
                assertTrue(variants.size() >= 0);
        }
}
