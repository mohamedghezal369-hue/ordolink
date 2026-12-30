package tn.ordolink.medicament;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class MedicamentSeedData implements CommandLineRunner {
    private final MedicamentRepository repository;
    public MedicamentSeedData(MedicamentRepository repository) { this.repository = repository; }

    @Override public void run(String... args) {
        if (repository.count() > 0) return;
        String[][] rows = {
            {"Paracetamol 500 mg", "Antalgique", "2.500"}, {"Ibuprofene 200 mg", "Anti-inflammatoire", "3.200"},
            {"Amoxicilline 1 g", "Antibiotique", "8.400"}, {"Metformine 850 mg", "Antidiabetique", "5.100"},
            {"Amlodipine 5 mg", "Cardiologie", "4.700"}, {"Atorvastatine 20 mg", "Cardiologie", "7.900"},
            {"Omeprazole 20 mg", "Gastro-enterologie", "3.600"}, {"Cetirizine 10 mg", "Antiallergique", "2.800"},
            {"Loratadine 10 mg", "Antiallergique", "3.000"}, {"Salbutamol inhalateur", "Pneumologie", "12.500"},
            {"Losartan 50 mg", "Cardiologie", "6.300"}, {"Ramipril 5 mg", "Cardiologie", "5.800"},
            {"Levothyroxine 50 mcg", "Endocrinologie", "4.200"}, {"Azithromycine 500 mg", "Antibiotique", "9.100"},
            {"Ciprofloxacine 500 mg", "Antibiotique", "7.400"}, {"Fluconazole 150 mg", "Antifongique", "6.900"},
            {"Warfarine 5 mg", "Anticoagulant", "8.200"}, {"Aspirine 100 mg", "Antiagregant", "2.100"},
            {"Prednisone 20 mg", "Corticoide", "4.900"}, {"Sertraline 50 mg", "Psychiatrie", "10.300"}
        };
        Map<String, UUID> ids = new HashMap<>();
        for (String[] row : rows) ids.put(row[0], UUID.randomUUID());
        Map<String, Set<UUID>> interactions = Map.of(
                "Aspirine 100 mg", Set.of(ids.get("Warfarine 5 mg")),
                "Warfarine 5 mg", Set.of(ids.get("Aspirine 100 mg"), ids.get("Ibuprofene 200 mg"), ids.get("Amoxicilline 1 g")),
                "Ibuprofene 200 mg", Set.of(ids.get("Warfarine 5 mg")),
                "Amoxicilline 1 g", Set.of(ids.get("Warfarine 5 mg")));
        var seed = new ArrayList<Medicament>();
        for (String[] row : rows) seed.add(new Medicament(ids.get(row[0]), row[0], row[1], new BigDecimal(row[2]), interactions.getOrDefault(row[0], Set.of())));
        repository.saveAll(seed);
    }
}
