package usecase.filter;

/** The use case describes results; an outer presenter decides how they are displayed. */
public interface FilterOutputBoundary {
    void prepareSuccessView(FilterOutputData outputData);
    void prepareFailView(String message);
}
