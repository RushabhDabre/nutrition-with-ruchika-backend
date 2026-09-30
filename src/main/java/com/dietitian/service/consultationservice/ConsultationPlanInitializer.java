package com.dietitian.service.consultationservice;

import com.dietitian.models.consultationmodels.ConsultationPlan;
import com.dietitian.repository.consultationrepository.ConsultationPlanRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ConsultationPlanInitializer implements ApplicationRunner {

    private final ConsultationPlanRepository repository;

    public ConsultationPlanInitializer(ConsultationPlanRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) {
            return;
        }

        repository.saveAll(List.of(
                defaultPlan("Basic", 4999, "A focused nutrition program for building consistent, sustainable habits.", 1),
                defaultPlan("Premium", 7999, "A structured program with closer follow-up and ongoing plan adjustments.", 2),
                defaultPlan("Elite", 11999, "A comprehensive nutrition program with intensive follow-up and personalization.", 3),
                defaultPlan("Platinum", 16999, "A high-touch nutrition program with priority support and maximum personalization.", 4)
        ));
    }

    private ConsultationPlan defaultPlan(String name, int price, String description, int order) {
        ConsultationPlan plan = new ConsultationPlan();
        plan.setName(name);
        plan.setPriceInr(price);
        plan.setDescription(description);
        plan.setCustomPlan(false);
        plan.setActive(true);
        plan.setDisplayOrder(order);
        return plan;
    }
}
