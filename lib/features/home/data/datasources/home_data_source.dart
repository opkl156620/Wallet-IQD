/// Raw home payload, in the shape a backend would return it.
abstract interface class HomeDataSource {
  Future<Map<String, Object?>> fetchOverview();
}
