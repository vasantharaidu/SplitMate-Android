import 'package:flutter_test/flutter_test.dart';
import 'package:pangu/main.dart';

void main() {
  testWidgets('Pangu app displays its foundation screen', (tester) async {
    await tester.pumpWidget(const PanguApp());

    expect(find.text('Pangu'), findsOneWidget);
    expect(find.text('Expenses, shared clearly.'), findsOneWidget);
  });
}
