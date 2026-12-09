package ro.aifitness.coach.service;

public final class BodyMassIndex {
    private BodyMassIndex() {}
    public static double calculate(double weightKg, double heightCm) {
        return weightKg / Math.pow(heightCm / 100, 2);
    }
    public static String category(double bmi) {
        if (bmi < 18.5) return "Subponderal";
        if (bmi < 25) return "Normoponderal";
        if (bmi < 30) return "Supraponderal";
        return "Obezitate";
    }
}
