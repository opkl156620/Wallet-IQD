import '../entities/home_overview.dart';
import '../repositories/home_repository.dart';

class GetHomeOverview {
  const GetHomeOverview(this._repository);

  final HomeRepository _repository;

  Future<HomeOverview> call() => _repository.getOverview();
}
