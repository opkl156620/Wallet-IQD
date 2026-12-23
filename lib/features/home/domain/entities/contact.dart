class Contact {
  const Contact({required this.id, required this.name});

  final String id;
  final String name;

  String get initial => name.isEmpty ? '' : name.substring(0, 1);
}
