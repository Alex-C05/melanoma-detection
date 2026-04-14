package com.melanin.controller.training;

import com.melanin.model.entity.TrainingJob;
import com.melanin.service.TrainingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/training")
public class TrainingController {

    @Autowired
    private TrainingService trainingService;

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getTrainingStatus() {
        return ResponseEntity.ok(trainingService.getTrainingStatus());
    }

    @GetMapping("/history")
    public ResponseEntity<List<TrainingJob>> getTrainingHistory() {
        return ResponseEntity.ok(trainingService.getTrainingHistory());
    }

    @PostMapping("/trigger")
    public ResponseEntity<Map<String, Object>> triggerTraining(
            @RequestParam(required = false, defaultValue = "MANUAL") String triggerType) {
        Map<String, Object> result = trainingService.triggerTraining(triggerType);
        boolean success = Boolean.TRUE.equals(result.get("success"));
        return success ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    @PostMapping("/deploy/{jobId}")
    public ResponseEntity<Map<String, Object>> deployModel(@PathVariable String jobId) {
        Map<String, Object> result = trainingService.deployModel(jobId);
        boolean success = Boolean.TRUE.equals(result.get("success"));
        return success ? ResponseEntity.ok(result) : ResponseEntity.badRequest().body(result);
    }

    @GetMapping("/job/{jobId}")
    public ResponseEntity<TrainingJob> getTrainingJob(@PathVariable String jobId) {
        TrainingJob job = trainingService.getTrainingJob(jobId);
        if (job == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(job);
    }
}
