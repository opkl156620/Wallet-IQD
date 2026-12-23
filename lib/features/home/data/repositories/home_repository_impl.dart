import '../../domain/entities/home_overview.dart';
import '../../domain/repositories/home_repository.dart';
import '../datasources/home_data_source.dart';
import '../models/home_overview_model.dart';

class HomeRepositoryImpl implements HomeRepository {
  const HomeRepositoryImpl(this._source);

  final HomeDataSource _source;

  @override
  Future<HomeOverview> getOverview() async =>
      HomeOverviewModel.fromJson(await _source.fetchOverview());
}
