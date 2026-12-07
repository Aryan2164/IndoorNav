# A* indoor navigation

A floor's configured graph models its walkable connections. Vertices are corridor waypoints and room entrances. Edges store direction, accessibility and measured distance. Routes stay within one building floor and dataset mode.

A* ranks the frontier by (f(n) = g(n) + h(n)), where (g(n)) sums configured edge costs. Both implementations use straight-line distance multiplied by the minimum of 1 and each valid edge's cost divided by its geometric length. That factor makes the heuristic a lower bound when configured costs are shorter than straight-line geometry. If the factor is zero, the search degenerates to Dijkstra's algorithm.

Routes require graph endpoints on the selected floor. A room destination uses its configured entrance association. Positioning can snap to a nearby waypoint within 4 metres. The doorway and connections must be verified against the actual building to keep a route from crossing walls. Continuous wall-aware map matching is outside the current implementation.

Android projects each good location estimate onto the nearest segment of the active route. Remaining distance uses configured edge costs and the fraction remaining on that segment. Off-route detection can recalculate from a nearby waypoint. An unavailable, stale or low-reliability position clears the route and pauses guidance until a fresh prediction is available.

Turn directions use the signed angle from the incoming to outgoing segment. Floor-plan Y coordinates increase downwards, so a positive cross product denotes a right turn. Walk time uses an assumed speed of 1.2 m/s.
