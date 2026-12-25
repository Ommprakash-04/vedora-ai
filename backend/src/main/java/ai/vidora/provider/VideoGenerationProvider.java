package ai.vidora.provider;

import java.nio.file.Path;

/**
 * Pluggable AI video generation provider contract.
 * Business logic interacts exclusively with this abstraction.
 */
public interface VideoGenerationProvider {

    String getProviderId();

    String getDisplayName();

    ProviderModels.Capabilities getCapabilities();

    boolean isConfigured();

    ProviderModels.HealthStatus healthCheck();

    ProviderModels.SubmissionResult submit(ProviderModels.GenerationCommand command);

    ProviderModels.PollResult pollStatus(String providerJobId);

    void downloadOutput(String outputVideoUrl, Path destinationFile);
}
