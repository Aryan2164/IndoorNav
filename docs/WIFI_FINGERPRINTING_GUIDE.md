# Wi-Fi fingerprinting and collection

Each phone scan samples AP signal strengths at a surveyed reference point. The radio map stores a reference-point label and coordinates for every accepted scan. Measurements vary with walls, body orientation, occupancy, phone hardware and the time of day. Collect independent sessions across those conditions.

## Capture and data quality

1. On the measured floor plan, assign stable reference-point codes and coordinates in metres.
2. Select the corresponding building, floor and point on Android. Hold the phone at that location.
3. Check that the device permits scanning. The app accepts observations newer than the scan request, rejects repeated and future timestamps, and keeps the strongest duplicate BSSID per scan.
4. A scan receives one ID and wall-clock timestamp. Each available original AP timestamp is stored separately. Cached and empty results never increment the target.
5. Collect separate sessions at each point. Queue them on Android. Review and verify them by floor in the dashboard before training.

Independent session separation defines the evaluation unit. Two uploads cut from the same physical capture are related data and should never be treated as independent sessions. Collect at different times and orientations instead.

## KNN

For a selected building, floor and mode, training creates an AP feature vocabulary from training rows. Normalize BSSIDs and make one vector per scan. Use -100 dBm for a missing AP by default. For vectors (a) and (b), Euclidean distance is (d(a,b) = \sqrt{\sum_i (a_i-b_i)^2}). KNN chooses the (k) nearest training vectors and uses inverse-distance weights. If a neighbor distance is zero, only zero-distance neighbors are used. The weighted coordinate estimate is (\hat{p} = \sum_j w_j p_j / \sum_j w_j).

The reliability score combines signal-space distance with AP overlap. Treat it as a heuristic. Real predictions with fewer than two matching known APs are rejected. Low-reliability predictions do not start navigation.

## Evaluation and limitations

Use real sessions from both training and held-out collection with coverage at every reference point. The vocabulary is built without held-out data. Report exact reference-point accuracy, mean, median, P90, maximum spatial error and the number of scans and sessions. If no complete session holdout is available, the model can serve an estimate with evaluation marked unavailable.

The synthetic dataset uses a log-distance approximation with noise. Its synthetic metrics only demonstrate the workflow. A physical field trial is required to measure real performance. Android enforces Wi-Fi scan throttling and permissions. Wait for OS-permitted scans rather than loosening the freshness criteria.
